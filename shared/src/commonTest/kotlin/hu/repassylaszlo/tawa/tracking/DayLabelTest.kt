package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.datePattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class DayLabelTest {
    private val saturday = LocalDate(2026, 12, 26)

    private fun label(pattern: String, locale: AppLocale) =
        dayLabel(saturday, datePattern(pattern, locale), locale)

    @Test
    fun `a Hungarian day is small and short`() =
        assertEquals("dec. 26., szo.", label("MMM d., EEE", AppLocale("hu")))

    @Test
    fun `an English day stays as it is`() = assertEquals("Sat, Dec 26", label("EEE, MMM d", AppLocale("en-US")))
}
