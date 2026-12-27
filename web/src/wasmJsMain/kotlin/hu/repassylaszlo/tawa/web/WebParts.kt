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
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.NotificationAccess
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
    scope: CoroutineScope,
) : AppParts {
    private val silent = SilentSound

    override val settingKeys: SettingKeys = AppChoices.KEYS

    override val notices = PopupNotices {}
    override val alarms: ReminderAlarms = LoopAlarms(notices)

    // The browser has no permission to ask for yet; the banners of the notifications stay hidden, as on the desktop.
    override val notificationAccess = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }

    // Without the gong (step 3d) the browser's sitting is silent; the screen still runs.
    override val signals: SittingSignals = OpenAppSittingSignals(silent, scope, keepAwake = {})

    // Kept in memory for now: a running sitting is lost when the page is reloaded (step 3, SittingDisk).
    override val sittingDisk: SittingDisk = MemorySittingDisk()

    override val backupPlaces: BackupPlaces = NoBackupPlaces
    override val release = LatestRelease { null }
    override val installer: UpdateInstaller = NoInstaller
    override val updateStorage: UpdateStorage = NoUpdateStorage
    override val relay = RelayAddress(RELAY_URL)

    override fun newSoundPreview(): SoundPreview = silent

    override fun hasOpenNotices(): Boolean = notices.shown.value.isNotEmpty()

    override fun appBuild(): AppBuild? = null
}

private object SilentSound : SoundPreview {
    override fun play(sound: GongSound) = Unit

    override fun stop() = Unit
}

private class MemorySittingDisk : SittingDisk {
    private val texts = mutableMapOf<String, String>()

    override val boot: Int = 0

    override fun read(key: String): String? = texts[key]

    override fun write(key: String, value: String?) {
        if (value == null) texts.remove(key) else texts[key] = value
    }
}

private object NoOwnFolder : OwnBackupFolder {
    override fun names(): List<String> = emptyList()

    override fun read(name: String): String? = null

    override fun write(name: String, text: String): String? = null

    override fun delete(id: String) = Unit
}

/** Backups have no folder in the browser yet (step 3c): nothing is written, and a copy that was not made says so. */
private object NoBackupPlaces : BackupPlaces {
    override val own: OwnBackupFolder = NoOwnFolder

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
