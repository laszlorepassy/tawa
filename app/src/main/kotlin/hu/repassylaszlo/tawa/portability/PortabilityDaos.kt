package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import javax.inject.Inject

/** The DAOs [BackupExporter] and [BackupImporter] share. */
data class PortabilityDaos @Inject constructor(
    val practiceDao: PracticeDao,
    val reminderSlotDao: ReminderSlotDao,
    val entryDao: EntryDao,
    val reminderOccurrenceDao: ReminderOccurrenceDao,
)
