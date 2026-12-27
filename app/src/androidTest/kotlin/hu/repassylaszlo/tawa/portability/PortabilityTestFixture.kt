package hu.repassylaszlo.tawa.portability

import android.content.Context
import androidx.room3.Room
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import hu.repassylaszlo.tawa.scheduling.FakeTimeProvider
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import io.mockk.mockk
import kotlin.time.Instant

private val FIXED_INSTANT: Instant = Instant.parse("2026-09-01T08:00:00Z")
private const val RESOLVE_DEADLINE_HOURS = 24L

class PortabilityTestFixture(context: Context) {
    val database: AppDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    val timeProvider: TimeProvider = FakeTimeProvider(FIXED_INSTANT)
    val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)

    private val daos = database.daos()
    private val occurrencePlanner = OccurrencePlanner(
        database.daos(),
        alarmScheduler,
        timeProvider,
        RESOLVE_DEADLINE_HOURS,
    )
    private val settings = mockk<SettingsBackup>(relaxed = true)
    val exporter = BackupExporter(daos, timeProvider, settings)
    val importer = BackupImporter(daos, database, alarmScheduler, occurrencePlanner, settings)

    fun close() = database.close()
}

fun practiceEntity(name: String, archived: Boolean = false, archivedAt: String? = null): PracticeEntity = PracticeEntity(
    name = name,
    colorArgb = 0,
    notes = null,
    archived = archived,
    archivedAt = archivedAt,
    createdAt = "2026-01-01T00:00:00Z",
)
