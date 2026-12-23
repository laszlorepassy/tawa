package hu.repassylaszlo.tawa.core.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import hu.repassylaszlo.tawa.core.data.dao.SyncDao
import hu.repassylaszlo.tawa.core.data.open
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase = AppDatabase.open(context)

    @Provides
    fun providePracticeDao(database: AppDatabase): PracticeDao = database.practiceDao()

    @Provides
    fun provideReminderSlotDao(database: AppDatabase): ReminderSlotDao = database.reminderSlotDao()

    @Provides
    fun provideEntryDao(database: AppDatabase): EntryDao = database.entryDao()

    @Provides
    fun provideReminderOccurrenceDao(database: AppDatabase): ReminderOccurrenceDao =
        database.reminderOccurrenceDao()

    @Provides
    fun provideStatisticsDao(database: AppDatabase): StatisticsDao = database.statisticsDao()

    @Provides
    fun provideMantraDao(database: AppDatabase): MantraDao = database.mantraDao()

    @Provides
    fun provideSyncDao(database: AppDatabase): SyncDao = database.syncDao()
}
