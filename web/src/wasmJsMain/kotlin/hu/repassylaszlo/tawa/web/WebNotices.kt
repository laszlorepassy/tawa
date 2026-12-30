@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.TextSizeRow
import hu.repassylaszlo.tawa.core.ui.ThemeRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.platform.LAST_BACKUP_KEY
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.ComeBackRow
import hu.repassylaszlo.tawa.reminding.ComeBackWatch
import hu.repassylaszlo.tawa.reminding.GeneralSectionContent
import hu.repassylaszlo.tawa.portability.WeeklyBackupDownload
import hu.repassylaszlo.tawa.portability.setWeeklyBackupOn
import hu.repassylaszlo.tawa.portability.weeklyBackupOn
import hu.repassylaszlo.tawa.reminding.SettingsScreen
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
 * The notes over the app: the offer of the notifications, while the browser was not asked yet, the install guide, while
 * the page is not installed, and the backup reminder, every 14 days without a backup. The offer and the install guide
 * have a button that hides them; the reminder has one that opens the backup screen ([onBackup]) and one that hides it.
 * None of them blocks the app underneath.
 *
 * [backupOpen] tells whether the backup screen is open; when it closes, the reminder is checked again, as a backup
 * made there clears it. [weekly] tells that a backup file was downloaded by itself, which the notice says.
 */
@Composable
fun WebNotices(
    backupOpen: Boolean,
    hasRecords: Boolean,
    weekly: WeeklyBackupDownload,
    comeBack: ComeBackWatch,
    onBackup: () -> Unit,
) {
    val missed by comeBack.shown.collectAsState()
    var installShown by remember { mutableStateOf(installGuideDue()) }
    var backupShown by remember { mutableStateOf(backupReminderDue()) }
    val downloaded by weekly.downloaded.collectAsState()
    // Put off until the page is loaded again: the next start checks and offers again.
    var notificationsLater by remember { mutableStateOf(false) }
    LaunchedEffect(backupOpen) {
        if (!backupOpen) backupShown = backupReminderDue()
    }
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        // With large text the notes can be higher than the screen; scrolled, their buttons can still be reached.
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Nothing to keep yet: the first start is not greeted with a warning.
            if (hasRecords) PersistentStorageNotice()
            // A browser asks only after a click, so the offer is a button, not the question itself.
            if (BrowserNotifications.permission == "default" && !notificationsLater) {
                Notice(
                    text = stringResource(Str.web_notifications_prompt),
                    action = stringResource(Str.web_notifications_allow),
                    onAction = BrowserNotifications::ask,
                    extra = {
                        TextButton(onClick = { notificationsLater = true }) {
                            Text(stringResource(Str.web_notifications_later))
                        }
                    },
                )
            }
            if (missed) {
                Notice(stringResource(Str.come_back_message), stringResource(Str.web_backup_dismiss), comeBack::dismiss)
            }
            if (installShown) {
                Notice(stringResource(Str.web_install_text), stringResource(Str.web_install_dismiss), onAction = {
                    storeNotice(INSTALL_DISMISSED_KEY, "1")
                    installShown = false
                })
            }
            if (downloaded) {
                Notice(
                    text = stringResource(Str.web_weekly_downloaded_text),
                    action = stringResource(Str.web_backup_dismiss),
                    onAction = weekly::dismiss,
                    extra = { TextButton(onClick = onBackup) { Text(stringResource(Str.web_backup_open)) } },
                )
            }
            if (backupShown && !backupOpen) {
                Notice(
                    text = stringResource(Str.web_backup_text),
                    action = stringResource(Str.web_backup_dismiss),
                    onAction = {
                        storeNotice(REMINDER_KEY, nowText())
                        backupShown = false
                    },
                    extra = { TextButton(onClick = onBackup) { Text(stringResource(Str.web_backup_open)) } },
                )
            }
        }
    }
}

/**
 * The settings of the web app, with the rows of the other apps that a browser has: the language and the theme (the
 * shared rows), the backup (which opens the backup screen through [onBackup]) and the notifications.
 */
@Composable
fun WebSettingsScreen(settings: WebSettings, onBackup: () -> Unit) {
    val choices by settings.choices.collectAsState()
    SettingsScreen(
        general = {
            Column {
                GeneralSectionContent(choices.language, settings::setLanguage)
                ThemeRow(choices.theme, systemLabel = stringResource(Str.settings_theme_system), onSelect = settings::setTheme)
                TextSizeRow(choices.textSize, settings::setTextSize)
                ComeBackRow()
                SettingsNavigationRow(
                    title = stringResource(Str.export_title),
                    subtitle = stringResource(Str.portability_export_supporting),
                    onClick = onBackup,
                    icon = TawaIcons.Export,
                )
                SettingsRowDivider()
                PersistentStorageRow()
                SettingsRowDivider()
                WeeklyDownloadRow()
                NotificationsRow()
                PushRow()
            }
        },
    )
}

/** The switch of the weekly download, in the settings and on the backup screen. */
@Composable
internal fun WeeklyDownloadRow() {
    var weeklyOn by remember { mutableStateOf(weeklyBackupOn()) }
    SettingsSwitchRow(
        title = stringResource(Str.web_weekly_title),
        checked = weeklyOn,
        onCheckedChange = {
            setWeeklyBackupOn(it)
            weeklyOn = it
        },
        icon = TawaIcons.Export,
    )
    SettingsRowDivider()
}

@Composable
internal fun Notice(
    text: String,
    action: String,
    onAction: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    Surface(tonalElevation = 3.dp, shape = MaterialTheme.shapes.medium) {
        // The buttons are under the text: beside it they squeeze it into a narrow column on a phone.
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Text(text, Modifier.padding(end = 12.dp))
            // A button that has no room beside the other goes under it, instead of breaking its word.
            FlowRow(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.End) {
                extra?.invoke()
                TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}
/**
 * Shown on an iPhone or iPod while the page is not installed (not started from the home screen), until it is dismissed.
 * The guide is about adding the page to the iPhone's home screen, so other browsers do not get it.
 */
private fun installGuideDue(): Boolean =
    isIphone() && !isInstalled() && loadNotice(INSTALL_DISMISSED_KEY) == null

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
internal fun isInstalled(): Boolean = js(
    """(() => (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches)
        || window.navigator.standalone === true)()""",
)

/** Whether the browser is on an iPhone or iPod (any browser there, not only Safari), from the user agent. */
private fun isIphone(): Boolean = js("/iPhone|iPod/.test(navigator.userAgent)")

private fun nowMillis(): Double = js("Date.now()")

/** The time now, as the text that is stored: whole milliseconds, as the other writer (the download) stores them. */
private fun nowText(): String = nowMillis().toLong().toString()

private fun loadNotice(key: String): String? = readNotice(key)?.toString()

private fun readNotice(key: String): JsString? = js("localStorage.getItem(key)")

private fun storeNotice(key: String, value: String): Unit = js("localStorage.setItem(key, value)")
