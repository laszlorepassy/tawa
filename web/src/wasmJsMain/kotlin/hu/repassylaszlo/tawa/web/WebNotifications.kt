@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.SittingCue
import hu.repassylaszlo.tawa.reminding.SittingSignals
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString
import kotlin.js.Promise

/**
 * The notifications of the browser. They come only while the page is open, and only when it is not the one in use:
 * on the page in use the app's own question and the gong say it.
 */
fun showNotification(title: String, body: String, tag: String): Unit = js(
    """void (() => {
        if (!('Notification' in window) || Notification.permission !== 'granted') return;
        if (document.visibilityState === 'visible' && document.hasFocus()) return;
        const options = { body, tag, icon: 'icons/icon-192.png' };
        const plain = () => { try { new Notification(title, options).onclick = () => window.focus(); } catch (e) {} };
        // Android and an installed iPhone page can notify only through the service worker.
        if (!navigator.serviceWorker) return plain();
        navigator.serviceWorker.getRegistration()
            .then((registration) => registration && registration.active
                ? registration.showNotification(title, options)
                : plain())
            .catch(plain);
    })()""",
)

/** `granted`, `denied`, `default` (not asked yet), or `unsupported`. */
private fun notificationPermission(): String = js("('Notification' in window) ? Notification.permission : 'unsupported'")

/** Must be called straight from a click, so the browser sees the user's gesture. */
private fun requestNotificationPermission(): Promise<JsString> = js("Notification.requestPermission()")

/**
 * What the browser says about the notifications, for the notice over the app and the row of the settings, so that an
 * answer given in one is seen in the other.
 */
object BrowserNotifications {
    var permission by mutableStateOf(notificationPermission())
        private set

    /** The user may have changed it in the browser's own settings. */
    fun refresh() {
        permission = notificationPermission()
    }

    /**
     * Asks the browser, when it was not asked before. It has to be called from a click, or shortly after one: a browser
     * that does not see the gesture shows nothing, and the question stays open for the next time.
     */
    fun ask() {
        refresh()
        if (permission != "default") return
        requestNotificationPermission().then { answer ->
            permission = answer.toString()
            answer
        }
    }
}

/** The end of a sitting is notified too. */
class NotifyAtSittingEnd(private val open: SittingSignals, private val texts: TextSource) : SittingSignals by open {
    override fun finish(endAt: Long, name: String?, cue: SittingCue) {
        open.finish(endAt, name, cue)
        val title = name ?: "Tawa"
        showNotification(title, texts.current().get(Str.web_notification_sitting_end), "tawa-sitting-$endAt")
    }
}

/** The notifications in the settings: whether they are on, and the button that asks the browser for them. */
@Composable
fun NotificationsRow() {
    LaunchedEffect(Unit) { BrowserNotifications.refresh() }
    val permission = BrowserNotifications.permission
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(Str.web_notifications_title))
        val status = when (permission) {
            "granted" -> Str.web_notifications_on
            "denied" -> Str.web_notifications_denied
            "default" -> Str.web_notifications_off
            else -> Str.web_notifications_unsupported
        }
        Text(stringResource(status))
        if (permission == "default") {
            TextButton(onClick = BrowserNotifications::ask) { Text(stringResource(Str.web_notifications_allow)) }
        }
    }
}
