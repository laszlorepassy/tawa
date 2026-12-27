package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalTime

private val CREATED_AT: Instant = Instant.parse("2026-09-01T08:00:00Z")

/** What each template promises. Creating them is `PracticePresetInstrumentedTest`'s job. */
class PracticePresetTest {
    private fun PresetPractice.times(): List<String> =
        toSlots().filter { it.enabled }.map { LocalTime.fromSecondOfDay(it.minuteOfDay * 60).toString() }

    @Test
    fun `Gompa is eight sittings a day, of five minutes each`() {
        val preset = PracticePreset.TAWA.practice
        val practice = preset.toPractice("Gompa", CREATED_AT)

        assertEquals(Str.preset_tawa, preset.nameRes)
        assertEquals("Gompa", practice.name)
        assertEquals(PracticeType.TIMED, practice.practiceType)
        assertEquals(5, practice.timerMinutes)
        assertEquals(8, practice.dailyGoal)
        assertEquals(
            listOf("06:00", "07:25", "09:45", "13:20", "16:00", "18:00", "20:00", "22:00"),
            preset.times(),
        )
    }

    @Test
    fun `the first one is for any practice, half an hour at seven in the morning`() {
        val preset = PracticePreset.entries.first().practice

        assertEquals(Str.preset_any, preset.nameRes)
        assertEquals(PracticeType.TIMED, preset.type)
        assertEquals(30, preset.timerMinutes)
        assertEquals(1, preset.dailyGoal)
        assertEquals(listOf("07:00"), preset.times())
    }

    @Test
    fun `Zazen is twenty-five minutes in the morning and in the evening`() {
        val preset = PracticePreset.ZAZEN.practice
        val practice = preset.toPractice("Zazen", CREATED_AT)

        assertEquals(Str.preset_zazen, preset.nameRes)
        assertEquals(PracticeType.TIMED, practice.practiceType)
        assertEquals(25, practice.timerMinutes)
        assertEquals(2, practice.dailyGoal)
        assertEquals(listOf("06:45", "20:00"), preset.times())
    }

    @Test
    fun `the two mantras are counted, once a day, at half past eight in the evening`() {
        listOf(
            PracticePreset.AVALOKITESHVARA to Str.preset_avalokiteshvara,
            PracticePreset.OTHER_MANTRA to Str.preset_other_mantra,
        )
            .forEach { (preset, name) ->
                val only = preset.practice
                val practice = only.toPractice("Mantra", CREATED_AT)

                assertEquals(name, only.nameRes)
                assertEquals(PracticeType.COUNT, practice.practiceType)
                assertEquals(1, practice.dailyGoal)
                assertEquals(listOf("20:30"), only.times())
            }
    }

    @Test
    fun `the default practice is only done or not, once a day, without a reminder`() {
        val preset = PracticePreset.DEFAULT.practice

        assertEquals(Str.preset_movement, preset.nameRes)
        assertEquals(PracticeType.UNTIMED, preset.type)
        assertEquals(1, preset.dailyGoal)
        assertEquals(emptyList(), preset.toSlots())
    }

    @Test
    fun `ngondro is five counted practices to 111 111, each at eight in the evening`() {
        val practices = listOf(
            PracticePreset.REFUGE,
            PracticePreset.BODHICITTA,
            PracticePreset.VAJRASATTVA,
            PracticePreset.MANDALA,
            PracticePreset.GURU_YOGA,
        ).map { it.practice }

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
            assertEquals(listOf("20:00"), it.times())
            assertEquals(111_111, it.mantraGoal)
        }
    }

    @Test
    fun `every practice has its own name and colour, and its times are in order`() {
        val practices = PracticePreset.entries.map { it.practice }

        assertEquals(practices.size, practices.map { it.nameRes }.toSet().size)
        assertEquals(practices.size, practices.map { it.color }.toSet().size)
        practices.forEach { practice ->
            val minutes = practice.toSlots().map { it.minuteOfDay }
            assertEquals(minutes.sorted(), minutes)
        }
    }
}
