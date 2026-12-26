package hu.repassylaszlo.tawa.core.ui.text

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** The language and the country that dates, numbers and names are written for, by its [tag], such as `hu-HU`. */
data class AppLocale(val tag: String) {
    val language: String get() = tag.substringBefore('-')

    /** Which day a week begins on. */
    val firstDayOfWeek: DayOfWeek get() = if (tag == "en-US") DayOfWeek.SUNDAY else DayOfWeek.MONDAY
}

/** Writes a day out in one language. */
fun interface DateWriter {
    fun format(date: LocalDate): String
}

enum class NameLength { FULL, SHORT, NARROW }

/** The date format of [locale] with the fields of [skeleton], such as `MMMMd`, in the order the language has them. */
expect fun localizedDateFormat(skeleton: String, locale: AppLocale): DateWriter

/** Dates by one of the patterns of the texts, such as `yyyy. MMMM d.`, with the names of [locale]. */
expect fun datePattern(pattern: String, locale: AppLocale): DateWriter

expect fun nameOfDay(day: DayOfWeek, length: NameLength, locale: AppLocale): String

/** "AM" or "PM", as [locale] has it. */
expect fun halfOfDay(isAfternoon: Boolean, locale: AppLocale): String

/** [number] with its digits in groups. */
expect fun groupedNumber(number: Long, locale: AppLocale): String

/** The order of names in a list; [String.compareTo] would sort accented and lowercase letters to the end. */
expect fun nameOrder(locale: AppLocale): Comparator<String>
