package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BackupImporterTest {
    private val importer = BackupImporter(
        daos = mockk(),
        database = mockk<AppDatabase>(),
        alarms = mockk<ReminderAlarms>(),
        occurrencePlanner = mockk<OccurrencePlanner>(),
        settings = mockk(),
    )

    @Test
    fun `the timer length and the daily goal are kept within their bounds`() {
        val json = validBackupJson()
            .replace("\"timerMinutes\": 5", "\"timerMinutes\": 500")
            .replace("\"enabled\": true", "\"enabled\": true, \"timerMinutes\": 0")
            .replace("\"dailyGoal\": 6", "\"dailyGoal\": 0")
        val practice = importer.parseAndValidate(json).practices.single()
        val entity = practice.toEntity()

        assertEquals(180, entity.timerMinutes)
        // Earlier versions could give a reminder time a length of its own.
        assertNull(practice.slots.single().toEntity(practiceId = 1).timerMinutes)
        assertEquals(1, entity.dailyGoal)
    }

    @Test
    fun `the practice type, the goal and the mala counts survive a round trip`() {
        val file = importer.parseAndValidate(validBackupJson()).practices.single()
        val entity = file.toEntity().copy(
            practiceType = "COUNT",
            dailyGoal = 12,
            malaOffset = 120,
            mantraOrder = 2,
            looseMantras = 45,
            mantraGoal = 111_111,
            weeklyGoal = 3,
        )
        val exported = entity.toBackup(file.slots, file.entries.map { it.copy(value = 7) })

        assertEquals(entity, exported.toEntity())
        assertEquals(7, exported.entryEntities(practiceId = 1L, slotIds = emptyMap()).single().value)
    }

    @Test
    fun `a file without a mantra goal has none, and one that cannot be is left out or cut`() {
        val practice = importer.parseAndValidate(validBackupJson()).practices.single()

        assertEquals(null, practice.toEntity().mantraGoal)
        assertEquals(null, practice.copy(mantraGoal = 0).toEntity().mantraGoal)
        assertEquals(99_999_999, practice.copy(mantraGoal = Int.MAX_VALUE).toEntity().mantraGoal)
    }

    @Test
    fun `a file of an earlier version has no weekly goal, and one that cannot be is left out or cut`() {
        val practice = importer.parseAndValidate(validBackupJson()).practices.single()

        assertNull(practice.toEntity().weeklyGoal)
        assertNull(practice.copy(weeklyGoal = 0).toEntity().weeklyGoal)
        assertEquals(7, practice.copy(weeklyGoal = 12).toEntity().weeklyGoal)
    }

    @Test
    fun `entries follow their slots, and one without its slot stays as an extra of its day`() {
        val practice = importer.parseAndValidate(validBackupJson()).practices.single()
        val done = practice.entries.single()
        val rows = practice.copy(
            entries = listOf(
                done,
                done.copy(slotId = null, status = "MISSED"),
                done.copy(slotId = -1),
                done.copy(slotId = 999),
                done.copy(slotId = 998, status = "MISSED"),
                done.copy(slotId = 999, date = "2026-08-29"),
            ),
        ).entryEntities(practiceId = 1L, slotIds = mapOf(10L to 99L))

        assertEquals(listOf(99L, 0L, -1L, -2L, -1L), rows.map { it.slotId })
        assertEquals(listOf(480, null, null, null, null), rows.map { it.minuteOfDay })
    }

    @Test
    fun `malas of an older file are gathered by day without a time, and a note stays`() {
        val practice = importer.parseAndValidate(validBackupJson()).practices.single()
        val entry = practice.entries.single()
        val rows = practice.copy(
            entries = listOf(
                entry.copy(value = 2),
                entry.copy(slotId = -1, value = 3),
                entry.copy(slotId = -2, value = 4),
                entry.copy(slotId = -3, note = "Calm"),
            ),
        ).entryEntities(practiceId = 1L, slotIds = mapOf(10L to 99L))

        assertEquals(
            setOf(
                listOf(99L, 2, "2026-08-30T00:00:00Z", null),
                listOf(-1L, 7, "2026-08-30T00:00:00Z", null),
                listOf(-3L, null, "2026-08-30T08:03:00Z", "Calm"),
            ),
            rows.map { listOf(it.slotId, it.value, it.answeredAt, it.note) }.toSet(),
        )
    }

    @Test
    fun `what is not a Tawa backup, or has a value the app could not work with, is refused`() {
        val broken = listOf(
            "tawa.backup" to "other.backup",
            "\"date\": \"2026-08-30\"" to "\"date\": \"yesterday\"",
            "\"createdAt\": \"2026-01-01T08:00:00Z\"" to "\"createdAt\": \"\"",
            "\"minuteOfDay\": 480" to "\"minuteOfDay\": 1440",
            "\"status\": \"COMPLETED\"" to "\"status\": \"UNKNOWN\"",
            "\"value\": null" to "\"value\": -1",
        ).map { (good, bad) -> validBackupJson().replace(good, bad) }

        (broken + "not json at all" + """{"format":"tawa.backup"}""").forEach { json ->
            val error = assertFailsWith<BackupException>(json) { importer.parseAndValidate(json) }
            assertEquals(ImportFailure.MalformedFile, error.failure)
        }
    }

    @Test
    fun `a file of a newer format version is refused by its number`() {
        val json = validBackupJson().replace(""""formatVersion": 1""", """"formatVersion": 99""")

        val error = assertFailsWith<BackupException> { importer.parseAndValidate(json) }
        assertEquals(ImportFailure.UnsupportedVersion(99), error.failure)
    }
}

private fun validBackupJson(): String = """
    {
      "format": "tawa.backup",
      "formatVersion": 1,
      "exportedAt": "2026-08-31T10:15:00Z",
      "exportedAtZone": "Europe/Budapest",
      "practices": [
        {
          "id": 1,
          "name": "Meditate",
          "colorArgb": -14575885,
          "notes": null,
          "archived": false,
          "archivedAt": null,
          "createdAt": "2026-01-01T08:00:00Z",
          "timerMinutes": 5,
          "practiceType": "TIMED",
          "dailyGoal": 6,
          "malaOffset": 0,
          "slots": [ { "id": 10, "minuteOfDay": 480, "enabled": true } ],
          "entries": [
            { "date": "2026-08-30", "slotId": 10, "status": "COMPLETED",
              "value": null, "answeredAt": "2026-08-30T08:03:00Z", "source": "NOTIFICATION" }
          ]
        }
      ]
    }
""".trimIndent()
