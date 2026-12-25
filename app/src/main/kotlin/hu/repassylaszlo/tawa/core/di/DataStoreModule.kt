package hu.repassylaszlo.tawa.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.portability.SettingsBackup
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.update.Updates
import javax.inject.Singleton

private const val REMINDER_SETTINGS_DATASTORE_NAME = "reminder_settings"

private val Context.reminderSettingsDataStore by preferencesDataStore(name = REMINDER_SETTINGS_DATASTORE_NAME)

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun provideReminderSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.reminderSettingsDataStore

    @Provides
    fun provideSettingsBackup(dataStore: DataStore<Preferences>): SettingsBackup =
        SettingsBackup(dataStore, SittingSettingsStore.KEYS + SittingSettingsStore.PHONE_KEYS + Updates.KEYS)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ReminderSettingsDataStoreEntryPoint {
    fun reminderSettingsDataStore(): DataStore<Preferences>
}
