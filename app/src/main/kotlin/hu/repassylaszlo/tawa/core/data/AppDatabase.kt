package hu.repassylaszlo.tawa.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
abstract class AppDatabase : RoomDatabase() {
    abstract fun practiceDao(): PracticeDao
    abstract fun reminderSlotDao(): ReminderSlotDao
    abstract fun entryDao(): EntryDao
    abstract fun reminderOccurrenceDao(): ReminderOccurrenceDao
    abstract fun statisticsDao(): StatisticsDao
    abstract fun mantraDao(): MantraDao

    companion object {
        const val DATABASE_NAME = "tawa.db"

        /** The database file [name] with every migration, so that an update keeps the data. */
        fun open(context: Context, name: String = DATABASE_NAME): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
    }
}

/**
 * For the Mantras screen, the order of the mantras and the single ones counted towards the next mala; for the reminder
 * times, the length of their sittings.
 */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE practices ADD COLUMN mantraOrder INTEGER")
        db.execSQL("ALTER TABLE practices ADD COLUMN looseMantras INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE reminder_slots ADD COLUMN timerMinutes INTEGER")
    }
}
