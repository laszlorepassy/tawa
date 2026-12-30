package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.ioDispatcher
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
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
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
import kotlinx.datetime.LocalDate

fun nearestPendingSlot(row: TodayPracticeRow, startMinute: Int): TodaySlot? = row.slots
    .filter { it.status == EntryStatus.UNKNOWN }
    .sortedBy { it.minuteOfDay }
    .minByOrNull { abs((it.minuteOfDay ?: startMinute) - startMinute) }

/** The id of no practice. */
private const val NO_PRACTICE = 0L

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
    /** That of the sitting; see [Sitting.setup]. */
    val setup: SittingSetup? = null,
    /** The [slotId] it had as a stopped one, before it was counted in. */
    val countedFrom: Long? = null,
    /** On the free timer: nothing was recorded, and there is no practice or entry to change. */
    val isFree: Boolean = false,
) {
    fun isSameEntry(other: SittingOutcome): Boolean =
        practiceId == other.practiceId && date == other.date && slotId == other.slotId
}

/**
 * Records finished sittings. The end alarm, the open screen and the next app start may all report the same
 * end; [settle] runs one at a time and takes the sitting away, so it is recorded once.
 */
@Suppress("TooManyFunctions")
class SittingRecorder @Suppress("LongParameterList") constructor(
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

    /** The sitting of [outcome], if it was stopped. */
    private var stopped: Sitting? = null

    /** The last sitting that was recorded, until its screen is closed or the next one starts. */
    val outcome: StateFlow<SittingOutcome?> = mutableOutcome.asStateFlow()

    /** The practices a sitting can belong to. */
    val timedPractices: Flow<List<Practice>> = practiceRepository.observeAll()
        .map { practices -> practices.filter { !it.archived && it.practiceType == PracticeType.TIMED } }

    fun forgetOutcome() {
        mutableOutcome.value = null
    }

    /** Writes the owner's [note] to the entry of [sitting]; a blank one takes it away. Outlives the screen. */
    @Suppress("InjectDispatcher")
    fun keepNote(sitting: SittingOutcome, note: String) {
        val kept = note.trim().ifEmpty { null }
        CoroutineScope(ioDispatcher).launch {
            mutex.withLock {
                // What was typed just before it was counted in arrives after that.
                val counted = mutableOutcome.value
                    ?.takeIf { it.countedFrom != null && it.copy(slotId = it.countedFrom).isSameEntry(sitting) }
                val target = counted ?: sitting
                entryDao.setNote(target.practiceId, target.date, target.slotId, kept)
                mutableOutcome.update {
                    if (it?.isSameEntry(target) == true) it.copy(note = kept) else it
                }
            }
        }
    }

    /**
     * Makes the stopped [sitting] one that is done, with the minutes it had: it answers its time, or the nearest one,
     * as if it had run out. Outlives the screen.
     */
    @Suppress("InjectDispatcher")
    fun countIn(sitting: SittingOutcome) {
        CoroutineScope(ioDispatcher).launch {
            mutex.withLock {
                val shown = mutableOutcome.value?.takeIf { it.isSameEntry(sitting) && it.interrupted }
                    ?: return@withLock
                val whole = stopped?.copy(interrupted = false) ?: return@withLock
                val entry = entryDao.findByPracticeAndDate(shown.practiceId, shown.date)
                    .find { it.slotId == shown.slotId } ?: return@withLock
                val slotId = record(shown.practiceId, whole) ?: return@withLock
                entry.note?.let { entryDao.setNote(shown.practiceId, shown.date, slotId, it) }
                entryDao.deleteByPracticeDateSlot(shown.practiceId, shown.date, shown.slotId)
                stopped = null
                mutableOutcome.value = shown.copy(
                    slotId = slotId, note = entry.note, interrupted = false, countedFrom = shown.slotId,
                )
            }
        }
    }

    /** Adds the [extra] minutes sat after the end to the entry of [sitting], once. Outlives the screen. */
    @Suppress("InjectDispatcher")
    fun addOvertime(sitting: SittingOutcome, extra: Int) {
        CoroutineScope(ioDispatcher).launch {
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
        CoroutineScope(ioDispatcher).launch { settle() }
    }

    /**
     * Records the minutes of a stopped sitting, and the running one if it is over. One from the page of a practice
     * goes to that. One whose practice was deleted meanwhile waits in [SittingStore.unassigned] for [assign], as may
     * those that former versions began without a practice, unless the [OpenPractice] they kept for them is there. The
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
        if (sitting.isFree) {
            mutableOutcome.value = SittingOutcome(
                NO_PRACTICE, sitting.name.orEmpty(), sitting.date, NO_SLOT, sitting.minutes,
                setup = sitting.setup, isFree = true,
            )
            return
        }
        val slot = sitting.slot?.takeIf { practiceRepository.findById(it.practiceId) != null }
        val chosen = sitting.practiceId?.takeIf { practiceRepository.findById(it) != null }
        val formerOpen = if (sitting.isOpen) openPractice.find()?.id else null
        val onlyPractice = timedPractices.first().singleOrNull()
        when {
            // An earlier version wrote its "Yes" at the start; how long it was is only known now.
            slot != null && sitting.recorded -> {
                val slotId = slot.slotId ?: NO_SLOT
                entryDao.setMinutes(slot.practiceId, sitting.date, slotId, sitting.minutes)
                show(slot.practiceId, sitting, slotId)
            }

            slot != null -> recordAndShow(slot.practiceId, sitting)

            chosen != null -> recordAndShow(chosen, sitting)

            formerOpen != null -> recordAndShow(formerOpen, sitting)

            onlyPractice != null && sitting.name == null -> recordAndShow(onlyPractice.id, sitting)

            else -> store.setUnassigned(store.unassigned.value + sitting)
        }
    }

    /** The answer to "which practice was it?" about the first waiting one; `null` leaves it unrecorded. */
    suspend fun assign(practiceId: Long?) = mutex.withLock {
        val sitting = store.unassigned.value.firstOrNull() ?: return@withLock
        if (practiceId != null) recordAndShow(practiceId, sitting)
        store.setUnassigned(store.unassigned.value.drop(1))
    }

    private suspend fun recordAndShow(practiceId: Long, sitting: Sitting) {
        record(practiceId, sitting)?.let { show(practiceId, sitting, it) }
    }

    /**
     * Answers the time the sitting belongs to, through the same path as a "Yes" on Today. With no such time
     * left, the sitting is an extra one of that day. One stopped early answers nothing. Returns the `slotId` of its
     * entry, `null` for a deleted practice.
     */
    private suspend fun record(practiceId: Long, sitting: Sitting): Long? {
        val practice = practiceRepository.findById(practiceId) ?: return null
        val date = LocalDate.parse(sitting.date)
        return if (sitting.interrupted) {
            entryWriter.addInterrupted(practiceId, date, sitting.minutes)
        } else {
            val row = rowOf(practice, date)
            val target = when (val started = sitting.slot) {
                // An open one without reminder times is always an extra: two devices must not both answer the same day.
                null -> nearestPendingSlot(row, sitting.startMinute)?.takeUnless { sitting.isOpen && it.slotId == null }
                else -> row.slots.find { it.slotId == started.slotId }
            }
            if (target == null) {
                entryWriter.addExtra(practiceId, date, minutes = sitting.minutes)
            } else {
                entryWriter.answerInApp(
                    practiceId, date, target.slotId, InAppEntryStatus.COMPLETED, target.occurrenceId,
                    minutes = sitting.minutes,
                )
                target.slotId ?: NO_SLOT
            }
        }
    }

    /** Nothing to say of a "Yes" that was taken back while the sitting ran. */
    private suspend fun show(practiceId: Long, sitting: Sitting, slotId: Long) {
        val practice = practiceRepository.findById(practiceId) ?: return
        val entry = entryDao.findByPracticeAndDate(practiceId, sitting.date).find { it.slotId == slotId } ?: return
        stopped = sitting.takeIf { it.interrupted }
        mutableOutcome.value = SittingOutcome(
            practiceId, practice.name, sitting.date, slotId, sitting.minutes, sitting.interrupted, entry.note,
            overtimeSince = sitting.endAt.takeIf { !sitting.interrupted && sitting.boot == store.boot },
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
