package hu.repassylaszlo.tawa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LicencesTest {
    @Test
    fun `the lines of a paragraph are joined, and list items and headings are kept apart`() {
        val markdown = "# Title\n\nSee [Kotlin](https://kotlinlang.org),\r\na language.\n- one\n  more\n- two\n\n" +
            "```\n# text\n   of a licence\n```\n"
        assertEquals(
            listOf(
                Paragraph("Title", isHeading = true),
                Paragraph("See Kotlin (https://kotlinlang.org), a language.\n- one more\n- two", isHeading = false),
                Paragraph("# text of a licence", isHeading = false),
            ),
            paragraphsOf(markdown),
        )
    }

    @Test
    fun `the app has its licence and the notices`() {
        assertTrue("Copyright (c) 2026 Laszlo Repassy" in licenceFile("LICENSE"))
        val headings = paragraphsOf(licenceFile("THIRD_PARTY_NOTICES.md")).filter { it.isHeading }.map { it.text }
        assertTrue(headings.containsAll(listOf("Constanza", "Zazen", "Apache License 2.0")), "$headings")
    }
}
