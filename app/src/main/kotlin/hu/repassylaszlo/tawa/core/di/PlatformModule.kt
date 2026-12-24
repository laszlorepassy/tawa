package hu.repassylaszlo.tawa.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.ui.AndroidTextSource
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.portability.AndroidBackupPlaces
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.reminding.AndroidSittingSignals
import hu.repassylaszlo.tawa.reminding.AndroidSoundPreview
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermission
import hu.repassylaszlo.tawa.reminding.NotificationPoster
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingPreferences
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SoundPreview
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderNotices

/** What the shared code leaves to the phone. */
@Module
@InstallIn(SingletonComponent::class)
interface PlatformModule {
    @Binds
    fun bindReminderAlarms(impl: AlarmScheduler): ReminderAlarms

    @Binds
    fun bindNotificationAccess(impl: NotificationPermission): NotificationAccess

    @Binds
    fun bindReminderNotices(impl: NotificationPoster): ReminderNotices

    @Binds
    fun bindSittingDisk(impl: SittingPreferences): SittingDisk

    @Binds
    fun bindSittingSignals(impl: AndroidSittingSignals): SittingSignals

    @Binds
    fun bindSoundPreview(impl: AndroidSoundPreview): SoundPreview

    @Binds
    fun bindBackupPlaces(impl: AndroidBackupPlaces): BackupPlaces

    @Binds
    fun bindTextSource(impl: AndroidTextSource): TextSource
}
