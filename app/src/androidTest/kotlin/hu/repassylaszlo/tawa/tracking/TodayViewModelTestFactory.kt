package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.reminding.NotificationPermission
import hu.repassylaszlo.tawa.reminding.NotificationPoster
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import io.mockk.every
import io.mockk.mockk

/** A [TodayViewModel] over this fixture's in-memory database, stopped by its `close`. */
fun PracticeRepositoryTestFixture.todayViewModel(
    entryWriter: EntryWriter = entryWriter(),
    alarmScheduler: AlarmScheduler = exactAlarmsAllowedScheduler(),
    notificationPermission: NotificationPermission = grantedNotificationPermission(),
    reminderSettingsStore: ReminderSettingsStore = neverAskedReminderSettingsStore(),
): TodayViewModel = register(
    TodayViewModel(
        practiceRepository, database.entryDao(), database.reminderOccurrenceDao(),
        entryWriter, alarmScheduler, notificationPermission, reminderSettingsStore,
        SelfReschedulingCurrentDateSource(timeProvider), presetCreator,
    ),
)

/** The real [EntryWriter] over this fixture's database, with a mocked [AlarmScheduler]. */
fun PracticeRepositoryTestFixture.entryWriter(): EntryWriter = EntryWriter(
    database, database.entryDao(), database.reminderOccurrenceDao(),
    mockk<AlarmScheduler>(relaxed = true),
    NotificationPoster(context),
    timeProvider,
)

fun exactAlarmsAllowedScheduler(): AlarmScheduler {
    val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
    every { alarmScheduler.canScheduleExactAlarms() } returns true
    return alarmScheduler
}
