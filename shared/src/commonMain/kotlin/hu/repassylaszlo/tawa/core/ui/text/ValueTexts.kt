package hu.repassylaszlo.tawa.core.ui.text

/**
 * The texts of one language, from the values that [TextValues.kt] was made with when the project was built. The same
 * texts as the Android app reads from its resources: a Hungarian text that is missing falls back on the English one.
 */
class ValueTexts private constructor(
    private val strings: Map<String, String>,
    private val plurals: Map<String, Map<String, String>>,
) : Texts {
    override fun get(text: Str, vararg args: Any): String = format(strings.getValue(text.name), args)

    // English and Hungarian have no other quantities than these two.
    override fun plural(text: Plural, count: Int, vararg args: Any): String {
        val quantities = plurals.getValue(text.name)
        return format(quantities["one"].takeIf { count == 1 } ?: quantities.getValue("other"), args)
    }

    // Without arguments there is no formatting, which would trip on a lone percent sign.
    private fun format(pattern: String, args: Array<out Any>): String =
        if (args.isEmpty()) pattern else formatText(pattern, strings.getValue("app_locale_tag"), args)

    companion object {
        val ENGLISH = ValueTexts(ENGLISH_STRINGS, ENGLISH_PLURALS)
        val HUNGARIAN = ValueTexts(HUNGARIAN_STRINGS, HUNGARIAN_PLURALS)
    }
}
