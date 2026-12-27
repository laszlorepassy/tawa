package hu.repassylaszlo.tawa.core.ui.text

import java.time.format.DateTimeFormatter

/** Java takes the fields only in this order; Android in any. */
private const val FIELD_ORDER = "yMEd"

actual fun localizedDateFormat(skeleton: String, locale: AppLocale): DateWriter =
    DateTimeFormatter.ofLocalizedPattern(skeleton.toList().sortedBy(FIELD_ORDER::indexOf).joinToString(""))
        .withLocale(locale.toJava())
        .asDateWriter()
