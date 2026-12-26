package hu.repassylaszlo.tawa.core.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.update.AndroidInstaller
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.SelfUpdate
import hu.repassylaszlo.tawa.update.UpdateDownload
import hu.repassylaszlo.tawa.update.Updates
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    fun provideLatestRelease(): LatestRelease = GitHubRelease()

    @Provides
    @Singleton
    fun provideSelfUpdate(
        @ApplicationContext context: Context,
        updates: Updates,
        installer: AndroidInstaller,
        timeProvider: TimeProvider,
    ): SelfUpdate = SelfUpdate(updates, installer, UpdateDownload(context.cacheDir.resolve("updates")), timeProvider)
}
