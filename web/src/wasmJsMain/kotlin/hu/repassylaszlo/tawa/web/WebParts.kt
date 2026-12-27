package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.di.AppParts
import hu.repassylaszlo.tawa.core.ui.AppChoices
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.portability.BackupFolder
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.OwnBackupFolder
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

    /** A reminder is heard too, when the sound switch is on; the pause is checked by the reminder loop. */
    override val notices = PopupNotices {
        if (settings.choices.value.reminderGong) gong.play(GongSound.SMALL_BOWL)
    }
    override val alarms: ReminderAlarms = LoopAlarms(notices)

    // The browser has no permission to ask for yet; the banners of the notifications stay hidden, as on the desktop.
    override val notificationAccess = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }

    // The screen is kept on by KeepScreenOn while the timer is shown; the gong sounds once a tap has enabled it.
    override val signals: SittingSignals = ChimeSignals(OpenAppSittingSignals(gong, scope, keepAwake = {}))

    override val sittingDisk: SittingDisk = LocalStorageSittingDisk()

    override val backupPlaces: BackupPlaces = BrowserBackupPlaces
    override val release = LatestRelease { null }
    override val installer: UpdateInstaller = NoInstaller
    override val updateStorage: UpdateStorage = NoUpdateStorage
    override val relay = RelayAddress(RELAY_URL)

    override fun newSoundPreview(): SoundPreview = gong

    override fun hasOpenNotices(): Boolean = notices.shown.value.isNotEmpty()

    override fun appBuild(): AppBuild? = null
}

private object NoOwnFolder : OwnBackupFolder {
    override fun names(): List<String> = emptyList()

    override fun read(name: String): String? = null

    override fun write(name: String, text: String): String? = null

    override fun delete(id: String) = Unit
}

/**
 * The copies before an import are kept in the browser's storage. A folder for the weekly backup is not in the browser
 * yet (step 3c): nothing is written there, and the folder is not offered.
 */
private object BrowserBackupPlaces : BackupPlaces {
    override val own: OwnBackupFolder = LocalStorageOwnFolder()

    override fun open(address: String): BackupFolder = NoOwnFolder

    override fun nameOf(address: String): String = address

    override fun keep(address: String) = Unit

    override fun forget(address: String) = Unit
}

private object NoUpdateStorage : UpdateStorage {
    override fun find(file: ReleaseFile): String? = null

    override suspend fun fetch(file: ReleaseFile): String? = null

    override fun clear() = Unit
}
