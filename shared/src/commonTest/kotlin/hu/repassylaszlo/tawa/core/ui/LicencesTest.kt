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
        val notice = licenceFile("NOTICE.md")
        assertTrue("Copyright (C) 2026 Laszlo Repassy" in notice)
        assertTrue("Additional permission under GNU GPL version 3 section 7" in notice)
        assertTrue("GNU GENERAL PUBLIC LICENSE" in licenceFile("LICENSE"))
        // The MIT licence of the code from Constanza and Zazen asks for these.
        val notices = licenceFile("THIRD_PARTY_NOTICES.md")
        assertTrue("Copyright (c) 2026 Jorge (jorgejiro)" in notices)
        assertTrue("Copyright (c) 2026 Andrea" in notices)
        val headings = paragraphsOf(notices).filter { it.isHeading }.map { it.text }
        assertTrue(headings.containsAll(listOf("Constanza", "Zazen", "Apache License 2.0")), "$headings")
    }
}
