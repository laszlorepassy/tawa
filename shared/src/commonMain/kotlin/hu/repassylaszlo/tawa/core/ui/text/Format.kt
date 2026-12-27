package hu.repassylaszlo.tawa.core.ui.text

/** Fills the `%1$s`-style places of [pattern] with [args], in the way of the language with [languageTag]. */
internal expect fun formatText(pattern: String, languageTag: String, args: Array<out Any>): String
