@file:OptIn(ExperimentalWasmJsInterop::class)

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

/** Whether the weekly backup is downloaded by itself. It is on until it is turned off. */
fun weeklyBackupOn(): Boolean = storedText(WEEKLY_SWITCH_KEY)?.toString() != "off"

fun setWeeklyBackupOn(on: Boolean) {
    if (on) removeText(WEEKLY_SWITCH_KEY) else storeText(WEEKLY_SWITCH_KEY, "off")
}

/**
 * The weekly backup in the browser, which has no folder: a backup file is downloaded when a week has passed since the
 * last backup, whether it was downloaded by hand or by this. The download is a plain click that the browser may block,
 * and [downloaded] tells the page to say so and to offer the download by hand.
 */
class WeeklyBackupDownload(private val exporter: BackupExporter, private val timeProvider: TimeProvider) {
    private val mutableDownloaded = MutableStateFlow(false)

    /** Set when a file was downloaded by itself; the page says so until [dismiss]. */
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
        if (!weeklyBackupDue(now, lastBackupMillis(), hasData = backup.practices.isNotEmpty())) return
        val saved = DownloadFile(exporter.fileName(), BACKUP_JSON_MIME_TYPE).write(exporter.serialize(backup))
        if (saved) mutableDownloaded.value = true
    }
}

/** When the last backup was downloaded, in epoch milliseconds; `null` when none was. */
private fun lastBackupMillis(): Long? = storedText(LAST_BACKUP_KEY)?.toString()?.toLongOrNull()

private fun storedText(key: String): JsString? = js("localStorage.getItem(key)")

private fun storeText(key: String, value: String): Unit = js("localStorage.setItem(key, value)")

private fun removeText(key: String): Unit = js("localStorage.removeItem(key)")
