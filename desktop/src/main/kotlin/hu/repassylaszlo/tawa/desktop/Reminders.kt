package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.reminding.PopupNotices
import hu.repassylaszlo.tawa.reminding.ReminderAnswers
import hu.repassylaszlo.tawa.reminding.ReminderLoop
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler

/**
 * The reminders of the desktop: the shared loop and answers from [ReminderLoop] and [ReminderAnswers], wired to the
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

    val answers = ReminderAnswers(graph.daos, graph.entryWriter, graph.timer, graph.recorder, graph.slotSittings)

    /** Called every few seconds, as [AppGraph.tick]. */
    suspend fun tick(paused: Boolean, presenting: Boolean) = loop.tick(paused, presenting)
}
