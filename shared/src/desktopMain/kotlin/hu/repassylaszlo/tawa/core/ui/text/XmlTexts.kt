package hu.repassylaszlo.tawa.core.ui.text

import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

private const val ESCAPE = '\\'
private const val UNICODE_DIGITS = 4
private const val HEX = 16

/**
 * The texts of one of Android's `strings.xml` files, which are packed into the desktop jar as they are. What the
 * file does not have comes from [fallback].
 */
class XmlTexts private constructor(resource: String, private val fallback: XmlTexts?) : Texts {
    private val strings = mutableMapOf<String, String>()

    /** By name, then by quantity. */
    private val plurals = mutableMapOf<String, Map<String, String>>()

    init {
        val file = checkNotNull(XmlTexts::class.java.getResourceAsStream(resource)) { "$resource is not in the jar" }
        val root = file.use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it).documentElement }
        root.elements("string").forEach { strings[it.getAttribute("name")] = unescape(it.textContent) }
        root.elements("plurals").forEach { plural ->
            plurals[plural.getAttribute("name")] =
                plural.elements("item").associate { it.getAttribute("quantity") to unescape(it.textContent) }
        }
    }

    override fun get(text: Str, vararg args: Any): String = format(find(text), args)

    // English and Hungarian have no other quantities than these two.
    override fun plural(text: Plural, count: Int, vararg args: Any): String {
        val quantities = findPlural(text)
        return format(quantities["one"].takeIf { count == 1 } ?: quantities.getValue("other"), args)
    }

    private fun find(text: Str): String = strings[text.name] ?: checkNotNull(fallback).find(text)

    private fun findPlural(text: Plural): Map<String, String> =
        plurals[text.name] ?: checkNotNull(fallback).findPlural(text)

    @Suppress("SpreadOperator") // Three short arguments at most.
    private fun format(pattern: String, args: Array<out Any>): String {
        // A lone percent sign is not a mistake in a text without arguments.
        if (args.isEmpty()) return pattern
        return pattern.format(Locale.forLanguageTag(strings.getValue("app_locale_tag")), *args)
    }

    companion object {
        val ENGLISH = XmlTexts("/tawa/values/strings.xml", fallback = null)
        val HUNGARIAN = XmlTexts("/tawa/values-hu/strings.xml", fallback = ENGLISH)
    }
}

private fun Element.elements(tag: String): List<Element> {
    val found = getElementsByTagName(tag)
    return (0 until found.length).map { found.item(it) as Element }
}

/** Android's rules: spaces are collapsed and trimmed, and what is meant literally stands after a backslash. */
internal fun unescape(raw: String): String {
    val text = raw.trim().replace(Regex("\\s+"), " ")
    return buildString {
        var i = 0
        while (i < text.length) {
            if (text[i] != ESCAPE || i + 1 == text.length) {
                append(text[i++])
                continue
            }
            when (val escaped = text[i + 1]) {
                'n' -> append('\n')
                't' -> append('\t')
                'u' -> {
                    append(text.substring(i + 2, i + 2 + UNICODE_DIGITS).toInt(HEX).toChar())
                    i += UNICODE_DIGITS
                }
                else -> append(escaped)
            }
            i += 2
        }
    }
}
