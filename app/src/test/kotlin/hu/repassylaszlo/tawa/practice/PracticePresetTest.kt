package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.Instant
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

private val CREATED_AT: Instant = Instant.parse("2026-09-01T08:00:00Z")

/** What each tick promises. Creating them is `PracticePresetInstrumentedTest`'s job. */
class PracticePresetTest {
    private fun PresetPractice.times(enabled: Boolean): List<String> =
        toSlots().filter { it.enabled == enabled }.map { LocalTime.ofSecondOfDay(it.minuteOfDay * 60L).toString() }

    @Test
    fun `TAWA is eight sittings a day, of ten minutes the first and the last and of five the others`() {
        val preset = PracticePreset.TAWA.practices.single()
        val practice = preset.toPractice("TAWA", CREATED_AT)

        assertEquals(R.string.preset_tawa, preset.nameRes)
        assertEquals("TAWA", practice.name)
        assertEquals(PracticeType.TIMED, practice.practiceType)
        assertEquals(5, practice.timerMinutes)
        assertEquals(8, practice.dailyGoal)
        assertEquals(
            listOf("06:00", "07:25", "09:45", "13:20", "16:00", "18:00", "20:00", "22:00"),
            preset.times(enabled = true),
        )
        assertEquals(emptyList(), preset.times(enabled = false))
        assertEquals(listOf(10, null, null, null, null, null, null, 10), preset.toSlots().map { it.timerMinutes })
    }

    @Test
    fun `the two mantras are counted, once a day, at half past eight in the evening`() {
        listOf(
            PracticePreset.AVALOKITESHVARA to R.string.preset_avalokiteshvara,
            PracticePreset.OTHER_MANTRA to R.string.preset_other_mantra,
        )
            .forEach { (preset, name) ->
                val only = preset.practices.single()
                val practice = only.toPractice("Mantra", CREATED_AT)

                assertEquals(name, only.nameRes)
                assertEquals(PracticeType.COUNT, practice.practiceType)
                assertEquals(1, practice.dailyGoal)
                assertEquals(listOf("20:30"), only.times(enabled = true))
                assertEquals(emptyList(), only.times(enabled = false))
            }
    }

    @Test
    fun `ngondro is five counted practices whose evening time is switched off`() {
        val practices = PracticePreset.NGONDRO.practices

        assertEquals(
            listOf(
                R.string.preset_refuge,
                R.string.preset_bodhicitta,
                R.string.preset_vajrasattva,
                R.string.preset_mandala,
                R.string.preset_guru_yoga,
            ),
            practices.map { it.nameRes },
        )
        practices.forEach {
            assertEquals(PracticeType.COUNT, it.type)
            assertEquals(emptyList(), it.times(enabled = true))
            assertEquals(listOf("20:30"), it.times(enabled = false))
        }
    }

    @Test
    fun `every practice has its own name and colour, and its times are in order`() {
        val practices = PracticePreset.entries.flatMap { it.practices }

        assertEquals(practices.size, practices.map { it.nameRes }.toSet().size)
        assertEquals(practices.size, practices.map { it.color }.toSet().size)
        practices.forEach { practice ->
            val minutes = practice.toSlots().map { it.minuteOfDay }
            assertEquals(minutes.sorted(), minutes)
        }
    }

    @Test
    fun `a second tap takes the tick away`() {
        val once = emptySet<PracticePreset>().toggled(PracticePreset.TAWA)

        assertEquals(setOf(PracticePreset.TAWA), once)
        assertEquals(emptySet(), once.toggled(PracticePreset.TAWA))
    }
}
