package hu.repassylaszlo.tawa.core.ui.text

import java.util.Locale

@Suppress("SpreadOperator") // A few short arguments at most.
internal actual fun formatText(pattern: String, languageTag: String, args: Array<out Any>): String =
    pattern.format(Locale.forLanguageTag(languageTag), *args)
