package hu.repassylaszlo.tawa.core.ui.text

// The texts use only `%n$s` and `%n$d` (see strings.xml), which need no locale in any language the app has.
private val PLACE = Regex("%(\\d+)\\$([sd])")

internal actual fun formatText(pattern: String, languageTag: String, args: Array<out Any>): String =
    PLACE.replace(pattern) { match ->
        val index = match.groupValues[1].toInt() - 1
        args[index].toString()
    }
