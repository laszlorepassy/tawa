package hu.repassylaszlo.tawa.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.SettingKeys
import hu.repassylaszlo.tawa.reminding.AndroidSoundPreview
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SoundPreview
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.update.AndroidInstaller
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateStorage
import javax.inject.Inject

/**
 * What the phone adds to [AppGraph]: the same platform parts Hilt already provides, handed over as they are.
 * The graph itself is made by [AppGraphModule].
 */
@Suppress("LongParameterList")
class AndroidAppParts @Inject constructor(
    @ApplicationContext private val context: Context,
    override val database: AppDatabase,
    override val dataStore: DataStore<Preferences>,
    override val texts: TextSource,
    override val alarms: ReminderAlarms,
    override val notices: ReminderNotices,
    override val notificationAccess: NotificationAccess,
    override val signals: SittingSignals,
    override val sittingDisk: SittingDisk,
    override val backupPlaces: BackupPlaces,
    override val release: LatestRelease,
    private val androidInstaller: AndroidInstaller,
    override val updateStorage: UpdateStorage,
    override val relay: RelayAddress,
) : AppParts {
    override val installer: UpdateInstaller get() = androidInstaller

    override val settingKeys: SettingKeys = SittingSettingsStore.PHONE_KEYS

    override fun newSoundPreview(): SoundPreview = AndroidSoundPreview(context)

    /** The phone has no pop-up reminders that could be open while the app is replaced. */
    override fun hasOpenNotices(): Boolean = false

    override fun appBuild(): AppBuild? = context.installedBuild()
}
