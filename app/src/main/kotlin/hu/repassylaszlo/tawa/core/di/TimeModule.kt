package hu.repassylaszlo.tawa.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.time.TimeProvider
import javax.inject.Singleton

/** The clock the shared [hu.repassylaszlo.tawa.core.di.AppGraph] also uses. */
@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()
}
