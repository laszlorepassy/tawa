package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import hu.repassylaszlo.tawa.tracking.TodayPracticeRow
import hu.repassylaszlo.tawa.tracking.TodaySlot
import hu.repassylaszlo.tawa.tracking.TodaySnapshot
import hu.repassylaszlo.tawa.tracking.buildTodayPracticeRow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

fun nearestPendingSlot(row: TodayPracticeRow, startMinute: Int): TodaySlot? = row.slots
    .filter { it.status == EntryStatus.UNKNOWN }
    .sortedBy { it.minuteOfDay }
    .minByOrNull { abs((it.minuteOfDay ?: startMinute) - startMinute) }

/**
 * What the last sitting was recorded as. [slotId] is that of its entry: negative for one beyond the reminder times,
 * [NO_SLOT] for a practice without any.
 */
data class SittingOutcome(
    val practiceId: Long,
    val name: String,
    val date: String,
    val slotId: Long,
    val minutes: Int,
    val interrupted: Boolean = false,
    val note: String? = null,
    /** When the sitting ran out, on the `elapsedRealtime` clock; `null` with no time to add after it. */
    val overtimeSince: Long? = null,
    /** Started from a reminder time, not on the Timer screen: closing it leads back to the reminders. */
    val fromReminder: Boolean = false,
    /** That of the sitting; see [Sitting.setup]. */
    val setup: SittingSetup? = null,
) {
    fun isSameEntry(other: SittingOutcome): Boolean =
        practiceId == other.practiceId && date == other.date && slotId == other.slotId
}

/** The timed [practices] but the [OpenPractice], and that one; `null` before it is there. */
data class FreePractices(val practices: List<Practice> = emptyList(), val open: Practice? = null)

/**
 * Records finished sittings. The end alarm, the open screen and the next app start may all report the same
 * end; [settle] runs one at a time and takes the sitting away, so it is recorded once.
 */
@Singleton
class SittingRecorder @Inject @Suppress("LongParameterList") constructor(
    private val store: SittingStore,
    private val practiceRepository: PracticeRepository,
    private val entryDao: EntryDao,
    private val reminderOccurrenceDao: ReminderOccurrenceDao,
    private val entryWriter: EntryWriter,
    private val waitingReminders: WaitingReminders,
    private val openPractice: OpenPractice,
) {
    private val mutex = Mutex()
    private val mutableOutcome = MutableStateFlow<SittingOutcome?>(null)

    /** The last sitting that was recorded, until its screen is closed or the next one starts. */
    val outcome: StateFlow<SittingOutcome?> = mutableOutcome.asStateFlow()

    /** The practices a freely started sitting can belong to. */
    val timedPractices: Flow<List<Practice>> = practiceRepository.observeAll()
        .map { practices -> practices.filter { !it.archived && it.practiceType == PracticeType.TIMED } }

    /** What can be chosen before a free sitting. */
    val freePractices: Flow<FreePractices> = timedPractices.map { practices ->
        val open = openPractice.find()
        FreePractices(practices.filter { it.id != open?.id }, open)
    }

    fun forgetOutcome() {
        mutableOutcome.value = null
    }

    /** Writes the owner's [note] to the entry of [sitting]; a blank one takes it away. Outlives the screen. */
    @Suppress("InjectDispatcher")
    fun keepNote(sitting: SittingOutcome, note: String) {
        val kept = note.trim().ifEmpty { null }
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                entryDao.setNote(sitting.practiceId, sitting.date, sitting.slotId, kept)
                mutableOutcome.update {
                    if (it?.isSameEntry(sitting) == true) it.copy(note = kept) else it
                }
            }
        }
    }

    /** Adds the [extra] minutes sat after the end to the entry of [sitting], once. Outlives the screen. */
    @Suppress("InjectDispatcher")
    fun addOvertime(sitting: SittingOutcome, extra: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                val shown = mutableOutcome.value?.takeIf { it.isSameEntry(sitting) && it.overtimeSince != null }
                    ?: return@withLock
                val minutes = shown.minutes + extra
                entryDao.setMinutes(shown.practiceId, shown.date, shown.slotId, minutes)
                mutableOutcome.update { it?.copy(minutes = minutes, overtimeSince = null) }
            }
        }
    }

    /** [settle] for a caller that is about to go away, such as a closing screen. */
    @Suppress("InjectDispatcher")
    fun settleSoon() {
        CoroutineScope(Dispatchers.IO).launch { settle() }
    }

    /**
     * Records the minutes of a stopped sitting, and the running one if it is over. One from the Timer screen goes
     * to the practice chosen for it, and an open one to the [OpenPractice]. One whose practice was deleted meanwhile
     * waits in [SittingStore.unassigned] for [assign], as those of former versions without a practice may do. The
     * reminders that waited for the end come after it, as only then is it known which of them it answered. It is always
     * carried through: [SittingTimer.followToEnd], which calls it, is cut short when the sitting is taken away.
     */
    suspend fun settle() = withContext(NonCancellable) {
        mutex.withLock {
            store.interrupted.value?.let {
                place(it)
                if (store.interrupted.value == it) store.setInterrupted(null)
            }
            store.running.value?.takeIf { it.isOver }?.let {
                place(it)
                if (store.running.value == it) store.setRunning(null)
            }
        }
        waitingReminders.release()
    }

    private suspend fun place(sitting: Sitting) {
        val slot = sitting.slot?.takeIf { practiceRepository.findById(it.practiceId) != null }
        val chosen = sitting.practiceId?.takeIf { practiceRepository.findById(it) != null }
        val onlyPractice = timedPractices.first().singleOrNull()
        when {
            // Its "Yes" was written at the start; how long it was is only known now.
            slot != null && sitting.recorded -> {
                val slotId = slot.slotId ?: NO_SLOT
                entryDao.setMinutes(slot.practiceId, sitting.date, slotId, sitting.minutes)
                show(slot.practiceId, sitting, slotId)
            }

            slot != null -> record(slot.practiceId, sitting)

            chosen != null -> record(chosen, sitting)

            sitting.isOpen -> record(openPractice.findOrAdd(), sitting)

            onlyPractice != null && sitting.name == null -> record(onlyPractice.id, sitting)

            else -> store.setUnassigned(store.unassigned.value + sitting)
        }
    }

    /** The answer to "which practice was it?" about the first waiting one; `null` leaves it unrecorded. */
    suspend fun assign(practiceId: Long?) = mutex.withLock {
        val sitting = store.unassigned.value.firstOrNull() ?: return@withLock
        if (practiceId != null) record(practiceId, sitting)
        store.setUnassigned(store.unassigned.value.drop(1))
    }

    /**
     * Answers the time the sitting belongs to, through the same path as a "Yes" on Today. With no such time
     * left, the sitting is an extra one of that day. One stopped early answers nothing.
     */
    private suspend fun record(practiceId: Long, sitting: Sitting) {
        val practice = practiceRepository.findById(practiceId) ?: return
        val date = LocalDate.parse(sitting.date)
        if (sitting.interrupted) {
            show(practiceId, sitting, entryWriter.addInterrupted(practiceId, date, sitting.minutes))
            return
        }
        val row = rowOf(practice, date)
        val target = when (val started = sitting.slot) {
            // An open one without reminder times is always an extra: two devices must not both answer the same day.
            null -> nearestPendingSlot(row, sitting.startMinute)?.takeUnless { sitting.isOpen && it.slotId == null }
            else -> row.slots.find { it.slotId == started.slotId }
        }
        val slotId = if (target == null) {
            entryWriter.addExtra(practiceId, date, minutes = sitting.minutes)
        } else {
            entryWriter.answerInApp(
                practiceId, date, target.slotId, InAppEntryStatus.COMPLETED, target.occurrenceId,
                minutes = sitting.minutes,
            )
            target.slotId ?: NO_SLOT
        }
        show(practiceId, sitting, slotId)
    }

    /** Nothing to say of a "Yes" that was taken back while the sitting ran. */
    private suspend fun show(practiceId: Long, sitting: Sitting, slotId: Long) {
        val practice = practiceRepository.findById(practiceId) ?: return
        val entry = entryDao.findByPracticeAndDate(practiceId, sitting.date).find { it.slotId == slotId } ?: return
        mutableOutcome.value = SittingOutcome(
            practiceId, practice.name, sitting.date, slotId, sitting.minutes, sitting.interrupted, entry.note,
            overtimeSince = sitting.endAt.takeIf { !sitting.interrupted && sitting.boot == store.boot },
            fromReminder = sitting.slot != null,
            setup = sitting.setup,
        )
    }

    private suspend fun rowOf(practice: Practice, date: LocalDate): TodayPracticeRow {
        val snapshot = TodaySnapshot(
            entriesToday = entryDao.findByPracticeAndDate(practice.id, date.toString()),
            unresolvedOccurrences = reminderOccurrenceDao.findUnresolved(),
            today = date,
        )
        return buildTodayPracticeRow(practice, practiceRepository.findSlotsFor(practice.id), snapshot)
    }
}
