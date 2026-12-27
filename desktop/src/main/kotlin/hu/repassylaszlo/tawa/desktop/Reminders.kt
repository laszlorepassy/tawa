package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SlotSittings
import hu.repassylaszlo.tawa.reminding.sittingSlot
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

/** The reminders on screen, which [ReminderPopup] draws. */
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

/** Shows the planned reminders at their time; [AppGraph.tick] calls [tick] every few seconds. */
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

    /** While something is [presenting], what is due waits; it may be too late by the end of that. */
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

/** What the buttons of a reminder do. */
class ReminderAnswers(
    private val daos: Daos,
    private val entryWriter: EntryWriter,
    private val timer: SittingTimer,
    private val recorder: SittingRecorder,
    private val slotSittings: SlotSittings,
) {
    /** Records the "Yes" of a practice that is only done or not. */
    suspend fun complete(occurrenceId: Long) =
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.COMPLETED)

    /** Starts the sitting, which answers the reminder at its end. */
    suspend fun startSitting(occurrenceId: Long) {
        val occurrence = daos.reminderOccurrenceDao.findById(occurrenceId) ?: return
        val plan = slotSittings.plan(occurrence.sittingSlot()) ?: return
        // One that has just run out must not be lost to this one.
        recorder.settle()
        recorder.forgetOutcome()
        timer.start(plan.copy(date = occurrence.scheduledDate))
    }

    suspend fun recordMalas(occurrenceId: Long, malas: Int) =
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.COMPLETED, malas)

    suspend fun decline(occurrenceId: Long) =
        entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.MISSED)
}

/**
 * The reminders of the desktop, which still live here: the loop that shows them and the answers of their buttons.
 * [AppGraph] has the rest of them.
 */
class DesktopReminders(private val graph: AppGraph, parts: DesktopParts) {
    val notices: PopupNotices = parts.notices

    private val loop = ReminderLoop(
        graph.daos,
        graph.planner,
        OccurrenceResolver(graph.daos, parts.alarms, RESOLVE_DEADLINE_HOURS),
        ReminderFireHandler(graph.daos, notices, graph.timeProvider, graph.sittingStore),
        notices,
        graph.timeProvider,
    )

    val answers = ReminderAnswers(graph.daos, graph.entryWriter, graph.timer, graph.recorder, graph.slotSittings)

    /** Called every few seconds, as [AppGraph.tick]. */
    suspend fun tick(paused: Boolean, presenting: Boolean) = loop.tick(paused, presenting)
}
