package hu.repassylaszlo.tawa

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.w3c.dom.Element
import org.w3c.dom.NodeList

/** The English and the Hungarian texts must be the same set, with the same arguments. */
class StringResourceParityTest {
    private val english = texts("values")
    private val hungarian = texts("values-hu")

    /** Every text by its name; a plural's are `name/quantity`. */
    private fun texts(folder: String): Map<String, String> {
        val file = File("../shared/src/androidMain/res/$folder/strings.xml")
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return root.childNodes.elements().filter { it.getAttribute("translatable") != "false" }.flatMap { text ->
            val name = text.getAttribute("name")
            when (text.tagName) {
                "plurals" -> text.childNodes.elements().map { "$name/${it.getAttribute("quantity")}" to it.textContent }
                else -> listOf(name to text.textContent)
            }
        }.toMap()
    }

    private fun NodeList.elements(): List<Element> = (0 until length).map(::item).filterIsInstance<Element>()

    private fun arguments(text: String): List<String> =
        Regex("""%(\d+\$)?[a-z%]""").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `both languages have the same texts and plural quantities`() {
        assertTrue(english.isNotEmpty())
        assertEquals(english.keys, hungarian.keys)
    }

    @Test
    fun `a translation takes the same arguments as its original`() {
        // "Every day" is the only quantity that leaves its number out, in both languages alike.
        english.forEach { (name, text) ->
            assertEquals(arguments(text), arguments(hungarian.getValue(name)), name)
        }
    }

    @Test
    fun `no text is left empty`() {
        (english + hungarian).forEach { (name, text) -> assertTrue(text.isNotBlank(), name) }
        assertTrue(hungarian.values.all { it.isNotBlank() })
    }
}
