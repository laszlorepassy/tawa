package hu.repassylaszlo.tawa.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease

@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    fun provideLatestRelease(): LatestRelease = GitHubRelease()
}
