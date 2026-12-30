package hu.repassylaszlo.tawa.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.ComeBackWatch
import hu.repassylaszlo.tawa.reminding.PopupNotices
import hu.repassylaszlo.tawa.reminding.ReminderLoop
import hu.repassylaszlo.tawa.reminding.ReminderQuestion
import hu.repassylaszlo.tawa.reminding.ReminderQuestionDialog
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.tracking.ReminderControls
import kotlinx.coroutines.CoroutineScope

/**
 * The reminders of the browser, with the shared loop and question that the desktop uses. The page shows them while it is
 * open; one that comes while the page is closed waits for the next opening (see web-terv.md, step 1c).
 */
class WebReminders(private val graph: AppGraph, parts: WebParts) {
    /** The reminder after some missed days, which [WebNotices] shows. */
    val comeBack = ComeBackWatch(graph.comeBack, graph.timeProvider) {
        parts.chime()
        val text = parts.texts.current().get(Str.come_back_message)
        showNotification("Tawa", text, "tawa-come-back")
    }

    /** The reminders on screen; [WebReminderQuestion] shows the first of them. */
    val notices: PopupNotices = parts.notices

    private val loop = ReminderLoop(
        graph.daos,
        graph.planner,
        OccurrenceResolver(graph.daos, parts.alarms, RESOLVE_DEADLINE_HOURS),
        ReminderFireHandler(graph.daos, notices, graph.timeProvider, graph.sittingStore),
        notices,
        graph.timeProvider,
    )

    /** The answers of a reminder; "Later" and the close of the question leave it on the Reminders screen. */
    val question = ReminderQuestion(graph.reminderAnswers) { notices.cancel(it) }

    /** Called every few seconds, as [AppGraph.tick]. A browser page is never "presenting", so that is always false. */
    suspend fun tick(paused: Boolean) {
        loop.tick(paused, presenting = false)
        if (!paused) comeBack.tick()
    }
}

/** The pause and the sound, behind the three dots of the Reminders screen, as on the desktop. */
fun webReminderControls(settings: WebSettings) = ReminderControls(
    isPaused = { settings.choices.collectAsState().value.paused },
    onResume = { settings.setPaused(false) },
    switches = { WebReminderSwitches(settings) },
)

@Composable
private fun WebReminderSwitches(settings: WebSettings) {
    val choices by settings.choices.collectAsState()
    SettingsSwitchRow(
        title = stringResource(Str.web_reminders_pause),
        checked = choices.paused,
        onCheckedChange = settings::setPaused,
        icon = TawaIcons.Pause,
    )
    SettingsRowDivider()
    SettingsSwitchRow(
        title = stringResource(Str.web_reminders_sound),
        checked = choices.reminderGong,
        onCheckedChange = settings::setReminderGong,
        icon = TawaIcons.Gong,
    )
    SettingsRowDivider()
}

/**
 * The first reminder on screen, asked over the app; the next one comes when it is answered. A "Yes" that starts a
 * sitting calls [onSitting], which opens its timer. [scope] outlives the question: the answer takes the reminder off
 * the screen at once, which leaves this function without a dialog, and a scope of the dialog would stop there.
 */
@Composable
fun WebReminderQuestion(reminders: WebReminders, scope: CoroutineScope, onSitting: () -> Unit) {
    val shown by reminders.notices.shown.collectAsState()
    val notice = shown.firstOrNull() ?: return
    ReminderQuestionDialog(
        notice = notice,
        question = reminders.question,
        onAnswered = {},
        onClosed = { reminders.question.later(notice) },
        onSitting = onSitting,
        scope = scope,
    )
}
