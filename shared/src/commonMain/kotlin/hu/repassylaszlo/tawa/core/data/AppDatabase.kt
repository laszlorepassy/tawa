package hu.repassylaszlo.tawa.core.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity

@Database(
    entities = [
        PracticeEntity::class,
        ReminderSlotEntity::class,
        EntryEntity::class,
        ReminderOccurrenceEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun practiceDao(): PracticeDao
    abstract fun reminderSlotDao(): ReminderSlotDao
    abstract fun entryDao(): EntryDao
    abstract fun reminderOccurrenceDao(): ReminderOccurrenceDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun mantraDao(): MantraDao

    companion object {
        const val DATABASE_NAME = "tawa.db"
    }
}

/** Room writes the `actual` of each target. */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Every migration, so that an update keeps the data. */
internal fun RoomDatabase.Builder<AppDatabase>.addAllMigrations(): RoomDatabase.Builder<AppDatabase> =
    addMigrations(MIGRATION_1_2)

/**
 * For the Mantras screen, the order of the mantras and the single ones counted towards the next mala; for the reminder
 * times, the length of their sittings.
 */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE practices ADD COLUMN mantraOrder INTEGER")
        connection.execSQL("ALTER TABLE practices ADD COLUMN looseMantras INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE reminder_slots ADD COLUMN timerMinutes INTEGER")
    }
}
