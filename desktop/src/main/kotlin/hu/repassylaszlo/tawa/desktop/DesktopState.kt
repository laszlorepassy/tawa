package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.reminding.AfterYes
import hu.repassylaszlo.tawa.reminding.Notice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What is on screen, and what the tray, the pop-ups and a second start of the app do to it. For the main thread. */
class DesktopState(private val reminders: DesktopReminders, private val scope: CoroutineScope, inTray: Boolean) {
    var isWindowOpen by mutableStateOf(!inTray)
        private set

    /** The window is only made at its first opening, but then it is kept: what was being edited waits in it. */
    var hasWindow by mutableStateOf(!inTray)
        private set

    /** Counts the requests to bring the window to the front. */
    var frontSignal by mutableIntStateOf(0)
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

    /** From the tray, by starting the app again, or for the answer to a reminder. */
    fun openWindow() {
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
        scope.launch { reminders.question.malas(notice, malas) }
    }

    /** The reminder stays on screen, so that it can still be answered. */
    fun stopAsking() {
        asking = null
    }

    private fun accept(notice: Notice) {
        // Asked at once, so that the malas question is up before the next click.
        if (notice.practiceType == PracticeType.COUNT) {
            asking = notice
            openWindow()
            return
        }
        // At once, so that a second click cannot start it again.
        reminders.notices.cancel(notice.occurrenceId)
        scope.launch {
            if (reminders.question.yes(notice) == AfterYes.SITTING_STARTED) {
                timerSignal++
                openWindow()
            }
        }
    }

    private fun decline(notice: Notice) {
        scope.launch { reminders.question.no(notice) }
    }

    /** It waits on the Reminders screen. */
    private fun postpone(notice: Notice) = reminders.question.later(notice)
}
