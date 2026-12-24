package hu.repassylaszlo.tawa.core.data

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import javax.inject.Inject

/** The practices and what belongs to them, for whatever needs several of these together. */
data class Daos @Inject constructor(
    val practiceDao: PracticeDao,
    val reminderSlotDao: ReminderSlotDao,
    val entryDao: EntryDao,
    val reminderOccurrenceDao: ReminderOccurrenceDao,
)

/** Where nothing is injected: on the desktop and in tests. */
fun AppDatabase.daos() = Daos(practiceDao(), reminderSlotDao(), entryDao(), reminderOccurrenceDao())
