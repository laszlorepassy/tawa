package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.open
import hu.repassylaszlo.tawa.core.di.AppParts
import hu.repassylaszlo.tawa.core.ui.platform.runningBuild
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.portability.SettingKeys
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.LoopAlarms
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.OpenAppSittingSignals
import hu.repassylaszlo.tawa.reminding.PopupNotices
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SoundPreview
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.sync.RELAY_URL
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.UpdateDownload
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateStorage
import kotlinx.coroutines.CoroutineScope

/**
 * The parts of the desktop app that [hu.repassylaszlo.tawa.core.di.AppGraph] does not make itself: the files, the
 * sound, the pop-ups, the PC's signals and the settings that only the desktop has.
 */
class DesktopParts(
    folder: DataFolder,
    private val scope: CoroutineScope,
    override val release: LatestRelease = GitHubRelease(),
    override val installer: UpdateInstaller = updateInstaller(folder),
    override val relay: RelayAddress = RelayAddress(RELAY_URL),
    keepAwake: () -> Unit = ::keepAwake,
) : AppParts {
    override val database: AppDatabase = AppDatabase.open(folder.resolve(AppDatabase.DATABASE_NAME))
    override val dataStore = PreferenceDataStoreFactory.create { folder.resolve("settings.preferences_pb") }
    private val gong = Gong(scope)

    val settings = DesktopSettings(dataStore, scope)
    override val texts = DesktopTextSource(settings)
    val autostart = Autostart(folder)

    /** The reminders on screen, which [DesktopReminders] shows. */
    override val notices: PopupNotices = PopupNotices(::chime)
    override val alarms: ReminderAlarms = LoopAlarms(notices)
    override val notificationAccess = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }
    override val settingKeys: SettingKeys = DesktopSettings.KEYS
    override val signals: SittingSignals = OpenAppSittingSignals(gong, scope, keepAwake)
    override val sittingDisk: SittingDisk = FileSittingDisk(folder)
    override val backupPlaces = DesktopBackupPlaces(folder)
    override val updateStorage: UpdateStorage = UpdateDownload(folder.resolve("updates"))

    /** The sound of a reminder, when the sound switch is on. */
    fun chime() {
        if (settings.choices.value.reminderGong) gong.play(GongSound.SMALL_BOWL)
    }

    override fun newSoundPreview(): SoundPreview = Gong(scope)

    override fun hasOpenNotices(): Boolean = notices.shown.value.isNotEmpty()

    override fun appBuild(): AppBuild? = runningBuild()
}
