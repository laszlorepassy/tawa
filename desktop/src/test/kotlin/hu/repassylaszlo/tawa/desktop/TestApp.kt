package hu.repassylaszlo.tawa.desktop

import androidx.lifecycle.ViewModelStoreOwner
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.appViewModels
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.NoInstaller
import hu.repassylaszlo.tawa.update.UpdateInstaller
import java.io.File
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

val TODAY: LocalDate = LocalDate(2026, 12, 23)
val NOON: LocalTime = LocalTime(12, 0)

class FakeTime(var date: LocalDate = TODAY, var time: LocalTime) : TimeProvider {
    override fun zone(): TimeZone = TimeZone.of("Europe/Budapest")

    override fun today(): LocalDate = date

    override fun now(): Instant = date.atTime(time).toInstant(zone())
}

/** The whole app on an empty data folder, without its windows. */
class TestApp(
    folder: File,
    now: LocalTime,
    relay: String = "",
    release: LatestRelease = LatestRelease { null },
    installer: UpdateInstaller = NoInstaller,
) : AutoCloseable {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** The ViewModels of the windows a test shows; [close] clears them before the database closes. */
    val viewModels: ViewModelStoreOwner = appViewModels()
    val time = FakeTime(time = now)
    val parts = DesktopParts(
        DataFolder(folder, isTrial = true), scope, release = release, installer = installer,
        relay = RelayAddress(relay), keepAwake = {},
    )
    val graph = AppGraph(parts, scope, time)
    val reminders = DesktopReminders(graph, parts)

    val shown: List<String> get() = reminders.notices.shown.value.map { it.practiceName }

    suspend fun addPractice(name: String, vararg times: LocalTime, type: String = "TIMED", goal: Int = 1): Long {
        val practice = PracticeEntity(
            name = name,
            colorArgb = 0xFF00796B.toInt(),
            notes = null,
            archivedAt = null,
            createdAt = time.now().toString(),
            practiceType = type,
            dailyGoal = goal,
        )
        val id = graph.database.practiceDao().insert(practice)
        times.forEach {
            val minute = it.toSecondOfDay() / 60
            graph.database.reminderSlotDao()
                .insert(ReminderSlotEntity(practiceId = id, minuteOfDay = minute, enabled = true))
        }
        return id
    }

    suspend fun entries(practiceId: Long): List<EntryEntity> = graph.database.entryDao().findByPracticeId(practiceId)

    suspend fun tick(now: LocalTime = time.time, paused: Boolean = false, presenting: Boolean = false) {
        time.time = now
        graph.tick()
        reminders.tick(paused, presenting)
    }

    override fun close() {
        viewModels.viewModelStore.clear()
        scope.cancel()
        graph.database.close()
    }
}
