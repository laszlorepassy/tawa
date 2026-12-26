package hu.repassylaszlo.tawa.core.ui

import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalTime

class TimeOfDayFormatTest {
    private fun format24(minuteOfDay: Int) = TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US")).format(minuteOfDay)

    private fun format12(minuteOfDay: Int) = TimeOfDayFormat(is24Hour = false, locale = AppLocale("en-US")).format(minuteOfDay)


    @Test
    fun `a 24-hour evening time keeps both halves two digits`() {
        assertEquals("21:05", format24(21 * MINUTES_PER_HOUR + 5))
    }

    @Test
    fun `a 24-hour time pads a single-digit minute`() {
        assertEquals("00:05", format24(5))
    }

    @Test
    fun `a 24-hour time pads a single-digit hour`() {
        assertEquals("08:00", format24(8 * MINUTES_PER_HOUR))
    }

    @Test
    fun `midnight is 00 00 on a 24-hour clock, not 24 00`() {
        assertEquals("00:00", format24(0))
    }

    @Test
    fun `noon is 12 00 on a 24-hour clock`() {
        assertEquals("12:00", format24(12 * MINUTES_PER_HOUR))
    }

    @Test
    fun `the last minute of the day is 23 59`() {
        assertEquals("23:59", format24(LAST_MINUTE_OF_DAY))
    }


    @Test
    fun `a 12-hour evening time wraps past noon and keeps the minute padded`() {
        assertEquals("9:05 PM", format12(21 * MINUTES_PER_HOUR + 5))
    }

    /** There is no `0 AM`: five past midnight is `12:05 AM`. */
    @Test
    fun `midnight is 12 05 AM, never 0 05 AM`() {
        assertEquals("12:05 AM", format12(5))
    }

    @Test
    fun `midnight on the hour is 12 00 AM`() {
        assertEquals("12:00 AM", format12(0))
    }

    /** Noon is `12:00 PM`. */
    @Test
    fun `noon is 12 00 PM`() {
        assertEquals("12:00 PM", format12(12 * MINUTES_PER_HOUR))
    }

    @Test
    fun `one minute before noon is still AM`() {
        assertEquals("11:59 AM", format12(12 * MINUTES_PER_HOUR - 1))
    }

    @Test
    fun `the last minute of the day is 11 59 PM`() {
        assertEquals("11:59 PM", format12(LAST_MINUTE_OF_DAY))
    }

    @Test
    fun `Hungarian puts the day period first`() {
        val hungarian = TimeOfDayFormat(is24Hour = false, locale = AppLocale("hu-HU"))
        assertEquals("de. 7:25", hungarian.format(7 * MINUTES_PER_HOUR + 25))
        assertEquals("du. 9:05", hungarian.format(21 * MINUTES_PER_HOUR + 5))
    }

    @Test
    fun `a 12-hour morning hour is not zero-padded`() {
        assertEquals("8:00 AM", format12(8 * MINUTES_PER_HOUR))
    }


    @Test
    fun `the hour cycle follows the setting and not the locale`() {
        val evening = 21 * MINUTES_PER_HOUR + 5
        assertEquals("21:05", TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US")).format(evening))
        assertEquals("9:05 PM", TimeOfDayFormat(is24Hour = false, locale = AppLocale("en-US")).format(evening))
    }

    /** `en-GB` writes the marker lower case. */
    @Test
    fun `British English writes the day period marker in lower case`() {
        val british = TimeOfDayFormat(is24Hour = false, locale = AppLocale("en-GB"))
        assertEquals("9:05 pm", british.format(21 * MINUTES_PER_HOUR + 5))
    }

    @Test
    fun `a 24-hour time is the same string in every locale`() {
        val evening = 21 * MINUTES_PER_HOUR + 5
        assertEquals("21:05", TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US")).format(evening))
        assertEquals("21:05", TimeOfDayFormat(is24Hour = true, locale = AppLocale("fr-FR")).format(evening))
        assertEquals("21:05", TimeOfDayFormat(is24Hour = true, locale = AppLocale("de-DE")).format(evening))
    }


    @Test
    fun `the LocalTime overload agrees with the minute-of-day overload`() {
        val format = TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US"))
        assertEquals(format.format(21 * MINUTES_PER_HOUR + 5), format.format(LocalTime(21, 5)))
    }

    @Test
    fun `seconds on the LocalTime are dropped rather than rendered`() {
        val format = TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US"))
        assertEquals("21:05", format.format(LocalTime(21, 5, 45)))
    }

    @Test
    fun `the hour cycle is readable back off the format`() {
        assertTrue(TimeOfDayFormat(is24Hour = true, locale = AppLocale("en-US")).is24Hour)
        assertTrue(!TimeOfDayFormat(is24Hour = false, locale = AppLocale("en-US")).is24Hour)
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60
        const val LAST_MINUTE_OF_DAY = 23 * MINUTES_PER_HOUR + 59
    }
}
