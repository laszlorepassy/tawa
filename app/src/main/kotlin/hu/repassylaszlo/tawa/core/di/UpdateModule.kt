package hu.repassylaszlo.tawa.core.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.UpdateDownload
import hu.repassylaszlo.tawa.update.UpdateStorage

@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    fun provideLatestRelease(): LatestRelease = GitHubRelease()

    @Provides
    fun provideUpdateStorage(@ApplicationContext context: Context): UpdateStorage =
        UpdateDownload(context.cacheDir.resolve("updates"))
}
