package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.AppOpening
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What is on screen, and what the tray, the pop-ups and a second start of the app do to it. For the main thread. */
class DesktopState(private val graph: AppGraph, private val scope: CoroutineScope, inTray: Boolean) {
    var isWindowOpen by mutableStateOf(!inTray)
        private set

    /** The window is only made at its first opening, but then it is kept: what was being edited waits in it. */
    var hasWindow by mutableStateOf(!inTray)
        private set

    /** Counts the requests to bring the window to the front. */
    var frontSignal by mutableIntStateOf(0)
        private set

    /** The last time the window was opened, by the user or for the answer to a reminder. */
    var opening by mutableStateOf(AppOpening(showsMenu = true))
        private set

    /** Counts the sittings started from a pop-up. */
    var timerSignal by mutableIntStateOf(0)
        private set

    /** The mantra practice whose malas are being asked for. */
    var asking by mutableStateOf<Notice?>(null)
        private set

    /** Set while there is no tray icon to quit from: Settings offers it then. */
    var quit by mutableStateOf<(() -> Unit)?>(null)

    val actions = ReminderActions(onYes = ::accept, onNo = ::decline, onLater = ::postpone)

    /** From the tray, or by starting the app again. A window that is open already only comes to the front. */
    fun openWindow() {
        if (!isWindowOpen) opening = AppOpening(showsMenu = true)
        showWindow()
    }

    private fun openForReminder() {
        opening = AppOpening(showsMenu = false)
        showWindow()
    }

    private fun showWindow() {
        hasWindow = true
        isWindowOpen = true
        frontSignal++
    }

    fun closeWindow() {
        isWindowOpen = false
        asking = null
    }

    fun recordMalas(notice: Notice, malas: Int) {
        asking = null
        scope.launch { graph.answers.recordMalas(notice.occurrenceId, malas) }
    }

    /** The reminder stays on screen, so that it can still be answered. */
    fun stopAsking() {
        asking = null
    }

    private fun accept(notice: Notice) {
        if (notice.practiceType == PracticeType.COUNT) {
            asking = notice
            openForReminder()
            return
        }
        // At once, so that a second click cannot start it again.
        graph.notices.cancel(notice.occurrenceId)
        scope.launch {
            if (notice.practiceType == PracticeType.UNTIMED) {
                graph.answers.complete(notice.occurrenceId)
                return@launch
            }
            graph.answers.startSitting(notice.occurrenceId)
            timerSignal++
            openForReminder()
        }
    }

    private fun decline(notice: Notice) {
        graph.notices.cancel(notice.occurrenceId)
        scope.launch { graph.answers.decline(notice.occurrenceId) }
    }

    /** It waits on the Reminders screen. */
    private fun postpone(notice: Notice) = graph.notices.cancel(notice.occurrenceId)
}
