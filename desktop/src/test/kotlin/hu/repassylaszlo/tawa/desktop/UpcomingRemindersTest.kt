package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.scheduling.pushTimes
import hu.repassylaszlo.tawa.scheduling.upcomingReminders
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class UpcomingRemindersTest {
    private val folder: File = createTempDirectory("tawa-upcoming").toFile()
    private val app = TestApp(folder, LocalTime(12, 0))

    @AfterTest
    fun tearDown() {
        app.close()
        folder.deleteRecursively()
    }

    private suspend fun upcoming(days: Int) = upcomingReminders(app.graph.daos, app.time, days).map {
        val local = it.at.toLocalDateTime(TimeZone.of("Europe/Budapest"))
        "${local.date.day} ${local.time} ${it.practiceName}"
    }

    @Test
    fun `the times still to come are listed, the earliest first`() = runBlocking<Unit> {
        app.addPractice("Shiné", LocalTime(6, 0), LocalTime(18, 0))
        app.addPractice("Yoga", LocalTime(13, 0))

        assertEquals(
            listOf("23 13:00 Yoga", "23 18:00 Shiné", "24 06:00 Shiné", "24 13:00 Yoga", "24 18:00 Shiné"),
            upcoming(2),
        )
    }

    @Test
    fun `reminders close together are pushed once, at the last of them`() {
        val start = app.time.now()
        fun after(vararg minutes: Int) = minutes.map { start + it.minutes }

        assertEquals(after(4, 9, 30), pushTimes(after(0, 0, 4, 9, 30)))
        assertEquals(emptyList(), pushTimes(emptyList()))
    }

    @Test
    fun `a day whose goal is met has none`() = runBlocking<Unit> {
        val id = app.addPractice("Shiné", LocalTime(18, 0), type = "UNTIMED")
        app.tick()
        val occurrence = app.graph.database.reminderOccurrenceDao().findByPracticeId(id).first()
        app.graph.reminderAnswers.complete(occurrence.id)

        assertEquals(listOf("24 18:00 Shiné"), upcoming(2))
    }
}
