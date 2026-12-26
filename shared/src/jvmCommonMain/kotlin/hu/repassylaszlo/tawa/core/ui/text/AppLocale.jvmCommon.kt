package hu.repassylaszlo.tawa.core.ui.text

import java.text.Collator
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaLocalDate

private const val MORNING_HOUR = 9
private const val EVENING_HOUR = 21

fun AppLocale.toJava(): Locale = Locale.forLanguageTag(tag)

internal fun DateTimeFormatter.asDateWriter() = DateWriter { format(it.toJavaLocalDate()) }

actual fun datePattern(pattern: String, locale: AppLocale): DateWriter =
    DateTimeFormatter.ofPattern(pattern, locale.toJava()).asDateWriter()

actual fun nameOfDay(day: DayOfWeek, length: NameLength, locale: AppLocale): String {
    val style = when (length) {
        NameLength.FULL -> TextStyle.FULL
        NameLength.SHORT -> TextStyle.SHORT
        NameLength.NARROW -> TextStyle.NARROW
    }
    return day.toJavaDayOfWeek().getDisplayName(style, locale.toJava())
}

actual fun halfOfDay(isAfternoon: Boolean, locale: AppLocale): String =
    DateTimeFormatter.ofPattern("a", locale.toJava())
        .format(LocalTime.of(if (isAfternoon) EVENING_HOUR else MORNING_HOUR, 0))

actual fun groupedNumber(number: Long, locale: AppLocale): String =
    NumberFormat.getIntegerInstance(locale.toJava()).format(number)

actual fun nameOrder(locale: AppLocale): Comparator<String> =
    Collator.getInstance(locale.toJava()).let { collator -> Comparator(collator::compare) }
