package hu.repassylaszlo.tawa.core.ui.text

import android.text.format.DateFormat

actual fun localizedDateFormat(skeleton: String, locale: AppLocale): DateWriter =
    datePattern(DateFormat.getBestDateTimePattern(locale.toJava(), skeleton), locale)
