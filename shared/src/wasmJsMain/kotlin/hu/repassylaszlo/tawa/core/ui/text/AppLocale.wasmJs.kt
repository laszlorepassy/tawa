package hu.repassylaszlo.tawa.core.ui.text

import hu.repassylaszlo.tawa.core.notYetOnWeb
import kotlinx.datetime.DayOfWeek

// The browser Intl API does these (step 3c).
actual fun localizedDateFormat(skeleton: String, locale: AppLocale): DateWriter =
    notYetOnWeb("localizedDateFormat (Intl)")

actual fun datePattern(pattern: String, locale: AppLocale): DateWriter = notYetOnWeb("datePattern (Intl)")

actual fun nameOfDay(day: DayOfWeek, length: NameLength, locale: AppLocale): String =
    notYetOnWeb("nameOfDay (Intl)")

actual fun halfOfDay(isAfternoon: Boolean, locale: AppLocale): String = notYetOnWeb("halfOfDay (Intl)")

actual fun groupedNumber(number: Long, locale: AppLocale): String = notYetOnWeb("groupedNumber (Intl)")

actual fun nameOrder(locale: AppLocale): Comparator<String> = notYetOnWeb("nameOrder (Intl.Collator)")
