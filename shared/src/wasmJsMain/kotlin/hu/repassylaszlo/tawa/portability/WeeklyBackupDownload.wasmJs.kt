@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter") // detekt does not see the parameters used in js() bodies.

package hu.repassylaszlo.tawa.portability

import androidx.sqlite.SQLiteException
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.platform.DownloadFile
import hu.repassylaszlo.tawa.core.ui.platform.LAST_BACKUP_KEY
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The local storage key of the weekly download's switch: "off" when it is turned off, nothing while it is on. */
private const val WEEKLY_SWITCH_KEY = "tawa.weekly-backup"

/**
 * The local storage key of the time (epoch milliseconds) the weekly download last tried to download a backup, whether
 * the browser let it through or not. It is kept apart from [LAST_BACKUP_KEY], which only a backup by hand sets.
 */
private const val WEEKLY_ATTEMPT_KEY = "tawa.weekly-backup-attempt"

/** Whether the weekly backup is downloaded by itself. It is on until it is turned off. */
fun weeklyBackupOn(): Boolean = storedText(WEEKLY_SWITCH_KEY)?.toString() != "off"

fun setWeeklyBackupOn(on: Boolean) {
    if (on) removeText(WEEKLY_SWITCH_KEY) else storeText(WEEKLY_SWITCH_KEY, "off")
}

/**
 * The weekly backup in the browser, which has no folder: a backup file is downloaded when a week has passed since the
 * last backup made by hand or tried by this. The download is a plain click that the browser may block, and the page
 * cannot tell; [downloaded] tells the page that the download was started, and the page says so and offers the download
 * by hand. A try that did not arrive is not repeated until the next week.
 */
class WeeklyBackupDownload(private val exporter: BackupExporter, private val timeProvider: TimeProvider) {
    private val mutableDownloaded = MutableStateFlow(false)

    /** Set when a download was started by itself; the page says so until [dismiss]. */
    val downloaded: StateFlow<Boolean> = mutableDownloaded.asStateFlow()

    fun dismiss() {
        mutableDownloaded.value = false
    }

    /** Downloads the backup when it is due and the switch is on. Called while the page is in front. */
    suspend fun checkDue() {
        if (!weeklyBackupOn()) return
        val backup = try {
            exporter.buildBackup()
        } catch (_: SQLiteException) {
            return
        }
        val now = timeProvider.now().toEpochMilliseconds()
        when (weeklyDownloadStep(now, lastBackupMillis(), hasData = backup.practices.isNotEmpty())) {
            WeeklyDownload.WAIT -> return
            // A new user's week starts now, and the first backup comes a week later.
            WeeklyDownload.START_COUNT -> storeText(WEEKLY_ATTEMPT_KEY, now.toString())
            WeeklyDownload.DOWNLOAD -> {
                storeText(WEEKLY_ATTEMPT_KEY, now.toString())
                val saved = DownloadFile(exporter.fileName(), BACKUP_JSON_MIME_TYPE).write(exporter.serialize(backup))
                if (saved) mutableDownloaded.value = true
            }
        }
    }
}

/**
 * When a backup was last made by hand or tried by the weekly download, in epoch milliseconds; `null` when neither was.
 */
private fun lastBackupMillis(): Long? =
    listOfNotNull(storedMillis(LAST_BACKUP_KEY), storedMillis(WEEKLY_ATTEMPT_KEY)).maxOrNull()

private fun storedMillis(key: String): Long? = storedText(key)?.toString()?.toLongOrNull()

private fun storedText(key: String): JsString? = js("localStorage.getItem(key)")

private fun storeText(key: String, value: String): Unit = js("localStorage.setItem(key, value)")

private fun removeText(key: String): Unit = js("localStorage.removeItem(key)")
