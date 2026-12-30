package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.reminding.ComeBackWatch
import hu.repassylaszlo.tawa.reminding.PopupNotices
import hu.repassylaszlo.tawa.reminding.ReminderLoop
import hu.repassylaszlo.tawa.reminding.ReminderQuestion
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler

/**
 * The reminders of the desktop: the shared loop and question from [ReminderLoop] and [ReminderQuestion], wired to the
 * desktop's pop-ups and alarms. [AppGraph] has the rest of them.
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

    /** The reminder after some missed days, which has a pop-up of its own. */
    val comeBack = ComeBackWatch(graph.comeBack, graph.timeProvider, parts::chime)

    val answers = graph.reminderAnswers

    /** The question on a pop-up: its answers, which take the pop-up down. */
    val question = ReminderQuestion(answers) { notices.cancel(it) }

    /** Called every few seconds, as [AppGraph.tick]. */
    suspend fun tick(paused: Boolean, presenting: Boolean) {
        loop.tick(paused, presenting)
        if (!paused && !presenting) comeBack.tick()
    }
}
