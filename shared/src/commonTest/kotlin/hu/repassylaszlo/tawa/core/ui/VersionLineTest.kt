package hu.repassylaszlo.tawa.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VersionLineTest {
    @Test
    fun `the branch and the commit follow the version, as far as they are known`() {
        assertEquals("2026-12-25 ⎇ main@8c88871*", versionLine("2026-12-25", "main@8c88871*"))
        assertEquals("2026-12-25", versionLine("2026-12-25", ""))
        assertEquals("⎇ main@8c88871", versionLine("", "main@8c88871"))
    }

    @Test
    fun `the link leads to the commit, whatever the name of the branch`() {
        val url = "$REPOSITORY_URL/commit/8c88871"
        val sources = listOf("main@8c88871", "main@8c88871*", "8c88871", "odd@name@8c88871")
        sources.forEach { assertEquals(url, commitUrl(it)) }
        assertNull(commitUrl(""))
    }
}
