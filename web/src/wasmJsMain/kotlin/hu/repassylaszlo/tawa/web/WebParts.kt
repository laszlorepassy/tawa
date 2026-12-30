package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.di.AppParts
import hu.repassylaszlo.tawa.core.ui.AppChoices
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.SettingKeys
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.OpenAppSittingSignals
import hu.repassylaszlo.tawa.reminding.PopupNotices
import hu.repassylaszlo.tawa.reminding.LoopAlarms
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SoundPreview
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import hu.repassylaszlo.tawa.sync.RELAY_URL
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.NoInstaller
import hu.repassylaszlo.tawa.update.ReleaseFile
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateStorage
import kotlinx.coroutines.CoroutineScope

/**
 * What the browser provides to the shared [hu.repassylaszlo.tawa.core.di.AppGraph]. Where a part is not written yet, it
 * does nothing (see the notes of step 3b in web-terv.md); nothing here throws.
 */
class WebParts(
    override val database: AppDatabase,
    override val dataStore: DataStore<Preferences>,
    override val texts: TextSource,
    private val settings: WebSettings,
    scope: CoroutineScope,
) : AppParts {
    private val gong = BrowserGong()

    override val settingKeys: SettingKeys = AppChoices.KEYS

    /** The sound of a reminder, when the sound switch is on. */
    fun chime() {
        if (settings.choices.value.reminderGong) gong.play(GongSound.SMALL_BOWL)
    }

    /** A reminder is heard too, when the sound switch is on; the pause is checked by the reminder loop. */
    override val notices = PopupNotices(::chime)
    override val alarms: ReminderAlarms = LoopAlarms(notices)

    // The browser's notifications are asked for in the settings (NotificationsRow); the app's banners stay hidden.
    override val notificationAccess = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }

    // The screen is kept on by KeepScreenOn while the timer is shown, and by WakeWhileSitting for the whole sitting; the
    // gong sounds once a tap has enabled it.
    override val signals: SittingSignals =
        NotifyAtSittingEnd(WakeWhileSitting(ChimeSignals(OpenAppSittingSignals(gong, scope, keepAwake = {})), scope), texts)

    override val sittingDisk: SittingDisk = LocalStorageSittingDisk()

    // The copies before an import are in the browser's storage. The browser has no folders for the backups: the weekly
    // backup is a download.
    override val backupPlaces: BackupPlaces = LocalStorageBackupPlaces(LocalStorageOwnFolder())
    override val release = LatestRelease { null }
    override val installer: UpdateInstaller = NoInstaller
    override val updateStorage: UpdateStorage = NoUpdateStorage
    override val relay = RelayAddress(RELAY_URL)

    override fun newSoundPreview(): SoundPreview = gong

    override fun hasOpenNotices(): Boolean = notices.shown.value.isNotEmpty()

    override fun appBuild(): AppBuild? = null
}

private object NoUpdateStorage : UpdateStorage {
    override fun find(file: ReleaseFile): String? = null

    override suspend fun fetch(file: ReleaseFile): String? = null

    override fun clear() = Unit
}
