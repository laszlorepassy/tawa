package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.ui.text.Str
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

        assertEquals(Str.preset_tawa, preset.nameRes)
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
    fun `Zazen is twenty-five minutes in the morning and in the evening`() {
        val preset = PracticePreset.ZAZEN.practices.single()
        val practice = preset.toPractice("Zazen", CREATED_AT)

        assertEquals(Str.preset_zazen, preset.nameRes)
        assertEquals(PracticeType.TIMED, practice.practiceType)
        assertEquals(25, practice.timerMinutes)
        assertEquals(2, practice.dailyGoal)
        assertEquals(listOf("06:45", "20:00"), preset.times(enabled = true))
        assertEquals(emptyList(), preset.times(enabled = false))
        assertEquals(listOf(null, null), preset.toSlots().map { it.timerMinutes })
    }

    @Test
    fun `the two mantras are counted, once a day, at half past eight in the evening`() {
        listOf(
            PracticePreset.AVALOKITESHVARA to Str.preset_avalokiteshvara,
            PracticePreset.OTHER_MANTRA to Str.preset_other_mantra,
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
    fun `the default practice is only done or not, once a day, without a reminder`() {
        val preset = PracticePreset.DEFAULT.practices.single()

        assertEquals(Str.preset_movement, preset.nameRes)
        assertEquals(PracticeType.UNTIMED, preset.type)
        assertEquals(1, preset.dailyGoal)
        assertEquals(emptyList(), preset.toSlots())
    }

    @Test
    fun `ngondro is five counted practices whose evening time is switched off`() {
        val practices = PracticePreset.NGONDRO.practices

        assertEquals(
            listOf(
                Str.preset_refuge,
                Str.preset_bodhicitta,
                Str.preset_vajrasattva,
                Str.preset_mandala,
                Str.preset_guru_yoga,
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
