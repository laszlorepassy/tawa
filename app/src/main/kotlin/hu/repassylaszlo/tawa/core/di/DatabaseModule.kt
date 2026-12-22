package hu.repassylaszlo.tawa.core.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DATABASE_NAME).build()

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
}
