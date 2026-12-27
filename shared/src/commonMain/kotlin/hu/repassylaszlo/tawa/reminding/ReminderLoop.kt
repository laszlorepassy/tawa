package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.NotificationEntryStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/** A reminder older than this was missed: the PC was off or asleep, or something was being shown full screen. */
private val ON_TIME: Duration = 2.minutes

/** How often the plan is made again even if nothing seems to have changed. */
private val PLAN_PERIOD: Duration = 1.hours

/** One reminder waiting on screen for its answer. */
data class Notice(val occurrenceId: Long, val practiceName: String, val practiceType: PracticeType)

/** The reminders on screen, which each platform draws its own way. */
class PopupNotices(private val onPosted: () -> Unit) : ReminderNotices {
    private val mutableShown = MutableStateFlow(emptyList<Notice>())
    val shown: StateFlow<List<Notice>> = mutableShown.asStateFlow()

    override fun postReminder(occurrenceId: Long, practiceName: String, practiceType: PracticeType): Boolean {
        val notice = Notice(occurrenceId, practiceName, practiceType)
        mutableShown.update { shown -> shown.filter { it.occurrenceId != occurrenceId } + notice }
        onPosted()
        return true
    }

    override fun cancel(occurrenceId: Long) =
        mutableShown.update { shown -> shown.filter { it.occurrenceId != occurrenceId } }
}

/** There is nothing to arm: [ReminderLoop] looks at the plan itself. */
class LoopAlarms(private val notices: PopupNotices) : ReminderAlarms {
    override fun canScheduleExactAlarms(): Boolean = true

    override fun schedule(occurrenceId: Long, atEpochMilli: Long): Boolean = true

    override fun cancel(occurrenceId: Long) = notices.cancel(occurrenceId)
}

/**
 * Shows the planned reminders at their time, on every platform that has no alarms of its own. The platform calls
 * [tick] every few seconds.
 */
class ReminderLoop(
    private val daos: Daos,
    private val planner: OccurrencePlanner,
    private val resolver: OccurrenceResolver,
    private val fireHandler: ReminderFireHandler,
    private val notices: PopupNotices,
    private val timeProvider: TimeProvider,
) {
    private var plannedAt: Instant? = null
    private var plannedDay: LocalDate? = null

    /** While something is presenting, what is due waits; it may be too late by the end of that. */
    suspend fun tick(paused: Boolean, presenting: Boolean) {
        val now = timeProvider.now()
        val today = timeProvider.today()
        // The clock can also have been set back.
        val isFresh = plannedAt?.let { (now - it) in Duration.ZERO..PLAN_PERIOD } ?: false
        if (!isFresh || plannedDay != today) {
            resolver.reconcile(now)
            resolver.sweepMidnight(today)
            planner.replanAll()
            plannedAt = now
            plannedDay = today
        }
        dropClosed()
        if (paused || !presenting) fireDue(now, paused)
    }

    /**
     * Of the missed ones only the latest is shown, if it is not too old either; the others just stay on Today. One that
     * waited for the end of a sitting is not missed.
     */
    private suspend fun fireDue(now: Instant, paused: Boolean) {
        val due = daos.reminderOccurrenceDao.findUnresolved()
            .filter { it.state == OccurrenceState.ARMED && it.scheduledAtEpochMs <= now.toEpochMilliseconds() }
            .sortedByDescending { it.scheduledAtEpochMs }
        val (onTime, missed) = due.partition {
            val late = now.toEpochMilliseconds() - it.scheduledAtEpochMs
            late <= ON_TIME.inWholeMilliseconds || fireHandler.hasWaited(it.id)
        }
        var shown = false
        // The earliest first, as they come one by one.
        onTime.asReversed().forEach { if (fireHandler.fire(it.id, silent = paused)) shown = true }
        missed.forEach { if (fireHandler.fire(it.id, silent = paused || shown)) shown = true }
    }

    /** Takes down what was answered elsewhere, deleted, or left from yesterday. */
    private suspend fun dropClosed() {
        for (notice in notices.shown.value) {
            val state = daos.reminderOccurrenceDao.findById(notice.occurrenceId)?.state
            // While it is being shown, it may still be ARMED for a moment.
            if (state !in OccurrenceState.OPEN) notices.cancel(notice.occurrenceId)
        }
    }
}

/** What the answers of a reminder write, as [ReminderQuestion] needs them. [ReminderAnswers] does it for real. */
interface ReminderAnswering {
    /** Records the "Yes" of a practice that is only done or not. */
    suspend fun complete(occurrenceId: Long)

    /** Starts the sitting, which answers the reminder at its end. `false` if it could not be started. */
    suspend fun startSitting(occurrenceId: Long): Boolean

    /**
     * Starts the sitting of a time of [date] that has no open reminder occurrence, as a "Begin" on Today does. Its
     * end answers the time directly. `false` if it could not be started.
     */
    suspend fun startSittingAt(slot: SittingSlot, date: String): Boolean

    suspend fun recordMalas(occurrenceId: Long, malas: Int)

    suspend fun decline(occurrenceId: Long)
}

/** What the buttons of a reminder do, the same on every platform. */
class ReminderAnswers(
    private val daos: Daos,
    private val entryWriter: EntryWriter,
    private val timer: SittingTimer,
    private val recorder: SittingRecorder,
    private val slotSittings: SlotSittings,
) : ReminderAnswering {
    override suspend fun complete(occurrenceId: Long) {
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.COMPLETED)
    }

    override suspend fun startSitting(occurrenceId: Long): Boolean {
        val occurrence = daos.reminderOccurrenceDao.findById(occurrenceId) ?: return false
        return startSittingAt(occurrence.sittingSlot(), occurrence.scheduledDate)
    }

    override suspend fun startSittingAt(slot: SittingSlot, date: String): Boolean {
        val plan = slotSittings.plan(slot) ?: return false
        // One that has just run out must not be lost to this one.
        recorder.settle()
        recorder.forgetOutcome()
        timer.start(plan.copy(date = date))
        return true
    }

    override suspend fun recordMalas(occurrenceId: Long, malas: Int) {
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.COMPLETED, malas)
    }

    override suspend fun decline(occurrenceId: Long) {
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.MISSED)
    }
}
