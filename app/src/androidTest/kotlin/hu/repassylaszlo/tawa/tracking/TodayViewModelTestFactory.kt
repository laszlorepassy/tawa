package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPoster
import hu.repassylaszlo.tawa.reminding.ReminderAnswering
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.util.UUID

/** A [TodayViewModel] over this fixture's in-memory database, stopped by its `close`. */
fun PracticeRepositoryTestFixture.todayViewModel(
    entryWriter: EntryWriter = entryWriter(),
    alarmScheduler: AlarmScheduler = exactAlarmsAllowedScheduler(),
    notificationPermission: NotificationAccess = grantedNotificationPermission(),
    reminderSettingsStore: ReminderSettingsStore = neverAskedReminderSettingsStore(),
): TodayViewModel = register(
    TodayViewModel(
        practiceRepository, database.entryDao(), database.reminderOccurrenceDao(),
        entryWriter, alarmScheduler, notificationPermission, reminderSettingsStore,
        SelfReschedulingCurrentDateSource(timeProvider),
        mockk<ReminderAnswering>(relaxed = true),
    ),
)

/** The real [EntryWriter] over this fixture's database, with a mocked [AlarmScheduler]. */
fun PracticeRepositoryTestFixture.entryWriter(): EntryWriter = EntryWriter(
    database.entryDao(), database.reminderOccurrenceDao(),
    mockk<AlarmScheduler>(relaxed = true),
    NotificationPoster(context),
    timeProvider,
    malaLog(),
)

fun PracticeRepositoryTestFixture.malaLog(): MalaLog = testMalaLog(context, database, timeProvider)

/** In a file of its own, since no two stores may share one. */
fun testMalaLog(context: Context, database: AppDatabase, timeProvider: TimeProvider): MalaLog {
    val file = File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
    return MalaLog(database, PreferenceDataStoreFactory.create { file }, timeProvider)
}

fun exactAlarmsAllowedScheduler(): AlarmScheduler {
    val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
    every { alarmScheduler.canScheduleExactAlarms() } returns true
    return alarmScheduler
}
