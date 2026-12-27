@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.MenuPage
import hu.repassylaszlo.tawa.core.ui.platform.LAST_BACKUP_KEY
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString

/** The local storage key of the install guide: set once the user has dismissed it. */
private const val INSTALL_DISMISSED_KEY = "tawa.install-guide-dismissed"

/**
 * The local storage key of the time the backup reminder last counted from: the first time it was checked, and the time
 * it was dismissed.
 */
private const val REMINDER_KEY = "tawa.backup-reminder"

/** Days without a backup after which the reminder is shown. */
private const val BACKUP_REMINDER_DAYS = 14.0

private const val MILLIS_PER_DAY = 24.0 * 60 * 60 * 1000

/**
 * The notes over the app: the install guide, while the page is not installed, and the backup reminder, every 14 days
 * without a backup. Each has a button that hides it; neither blocks the app underneath.
 */
@Composable
fun WebNotices() {
    var installShown by remember { mutableStateOf(installGuideDue()) }
    var backupShown by remember { mutableStateOf(backupReminderDue()) }
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (installShown) {
                Notice(stringResource(Str.web_install_text), stringResource(Str.web_install_dismiss)) {
                    storeNotice(INSTALL_DISMISSED_KEY, "1")
                    installShown = false
                }
            }
            if (backupShown) {
                Notice(stringResource(Str.web_backup_text), stringResource(Str.web_backup_dismiss)) {
                    storeNotice(REMINDER_KEY, nowText())
                    backupShown = false
                }
            }
        }
    }
}

/**
 * The settings of the web app. The notifications cannot be turned on in the browser yet, so this only says that they
 * are off; the rest of the settings come with step 3c's screen (see web-terv.md).
 */
@Composable
fun WebSettingsScreen() = MenuPage(stringResource(Str.menu_settings)) {
    Text(
        text = stringResource(Str.web_notifications_off),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun Notice(text: String, action: String, onDismiss: () -> Unit) {
    Surface(tonalElevation = 3.dp, shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f).padding(vertical = 8.dp))
            TextButton(onClick = onDismiss) { Text(action) }
        }
    }
}

/** Shown while the page is not installed (not started from the home screen), until it is dismissed. */
private fun installGuideDue(): Boolean = !isInstalled() && loadNotice(INSTALL_DISMISSED_KEY) == null

/**
 * Shown when the last backup, or the last time the reminder was checked or dismissed, is 14 days or more ago. The first
 * check starts the count, so a new user is not reminded at once.
 */
private fun backupReminderDue(): Boolean {
    val now = nowMillis()
    val reminded = loadNotice(REMINDER_KEY)?.toDoubleOrNull() ?: now.also { storeNotice(REMINDER_KEY, nowText()) }
    val backedUp = loadNotice(LAST_BACKUP_KEY)?.toDoubleOrNull() ?: 0.0
    return now - maxOf(reminded, backedUp) >= BACKUP_REMINDER_DAYS * MILLIS_PER_DAY
}

/** Whether the page runs as an installed app: the standalone display mode, or iOS's own flag for it. */
private fun isInstalled(): Boolean = js(
    """(() => (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches)
        || window.navigator.standalone === true)()""",
)

private fun nowMillis(): Double = js("Date.now()")

/** The time now, as the text that is stored: whole milliseconds, as the other writer (the download) stores them. */
private fun nowText(): String = nowMillis().toLong().toString()

private fun loadNotice(key: String): String? = readNotice(key)?.toString()

private fun readNotice(key: String): JsString? = js("localStorage.getItem(key)")

private fun storeNotice(key: String, value: String): Unit = js("localStorage.setItem(key, value)")
