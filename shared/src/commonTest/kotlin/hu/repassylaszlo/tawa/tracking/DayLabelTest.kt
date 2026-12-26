package hu.repassylaszlo.tawa.tracking

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class DayLabelTest {
    private val saturday = LocalDate.of(2026, 12, 26)

    private fun label(pattern: String, locale: Locale) =
        dayLabel(saturday, DateTimeFormatter.ofPattern(pattern, locale), locale)

    @Test
    fun `a Hungarian day is small and short`() =
        assertEquals("dec. 26., szo.", label("MMM d., EEE", Locale.forLanguageTag("hu")))

    @Test
    fun `an English day stays as it is`() = assertEquals("Sat, Dec 26", label("EEE, MMM d", Locale.ENGLISH))
}
