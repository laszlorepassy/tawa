package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import javax.inject.Inject

/** The DAOs [OccurrencePlanner] and [OccurrenceResolver] share. */
data class SchedulingDaos @Inject constructor(
    val practiceDao: PracticeDao,
    val reminderSlotDao: ReminderSlotDao,
    val reminderOccurrenceDao: ReminderOccurrenceDao,
)
