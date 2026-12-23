package hu.repassylaszlo.tawa.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.sync.RELAY_URL
import hu.repassylaszlo.tawa.sync.RelayAddress

@Module
@InstallIn(SingletonComponent::class)
object SyncModule {
    @Provides
    fun provideRelayAddress(): RelayAddress = RelayAddress(RELAY_URL)
}
