package hu.repassylaszlo.tawa.core.data

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.data.dao.PracticeDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderSlotDao
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import hu.repassylaszlo.tawa.core.data.dao.SyncDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity

@Database(
    entities = [
        PracticeEntity::class,
        ReminderSlotEntity::class,
        EntryEntity::class,
        ReminderOccurrenceEntity::class,
        SyncItemEntity::class,
    ],
    version = 5,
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
    abstract fun syncDao(): SyncDao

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
    addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

/**
 * For the Mantras screen, the order of the mantras and the single ones counted towards the next mala; for the reminder
 * times, the length of their sittings.
 */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE practices ADD COLUMN mantraOrder INTEGER")
        connection.execSQL("ALTER TABLE practices ADD COLUMN looseMantras INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE reminder_slots ADD COLUMN timerMinutes INTEGER")
    }
}

private const val WITH_SYNC = 3
private const val WITH_MANTRA_GOAL = 4
private const val WITH_WEEKLY_GOAL = 5

private const val IS_MALA_DAY = "slotId < 0 AND value IS NOT NULL"
private const val SAME_DAY = "other.practiceId = entries.practiceId AND other.date = entries.date " +
    "AND other.slotId < 0 AND other.value IS NOT NULL"

/**
 * The journal of the sync with other devices, empty until there is one; the notes on sittings; and malas by day only:
 * one row for those of a day without a reminder, and no time in any of them.
 */
private val MIGRATION_2_3 = object : Migration(2, WITH_SYNC) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `sync_items` (`kind` TEXT NOT NULL, `practice` TEXT NOT NULL, " +
                "`uid` TEXT NOT NULL, `atEpochMs` INTEGER NOT NULL, `content` TEXT, `aliasOf` TEXT, " +
                "`localId` INTEGER, PRIMARY KEY(`kind`, `practice`, `uid`))",
        )
        connection.execSQL("ALTER TABLE entries ADD COLUMN note TEXT")
        connection.execSQL(
            "UPDATE entries SET value = (SELECT SUM(other.value) FROM entries AS other WHERE $SAME_DAY) " +
                "WHERE $IS_MALA_DAY AND slotId = (SELECT MAX(other.slotId) FROM entries AS other WHERE $SAME_DAY)",
        )
        connection.execSQL(
            "DELETE FROM entries WHERE $IS_MALA_DAY AND EXISTS " +
                "(SELECT 1 FROM entries AS other WHERE $SAME_DAY AND other.slotId > entries.slotId)",
        )
        connection.execSQL(
            "UPDATE entries SET answeredAt = date || 'T00:00:00Z', minuteOfDay = NULL WHERE value IS NOT NULL",
        )
    }
}

/** The goal of all the mantras of a practice. */
private val MIGRATION_3_4 = object : Migration(WITH_SYNC, WITH_MANTRA_GOAL) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE practices ADD COLUMN mantraGoal INTEGER")
    }
}

/** The weekly goal of a practice. */
private val MIGRATION_4_5 = object : Migration(WITH_MANTRA_GOAL, WITH_WEEKLY_GOAL) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE practices ADD COLUMN weeklyGoal INTEGER")
    }
}
