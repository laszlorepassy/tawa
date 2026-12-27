package hu.repassylaszlo.tawa.core.ui

import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import kotlin.test.Test
import kotlin.test.assertEquals

class WebsiteUrlTest {
    @Test
    fun `the website is the Hungarian one in Hungarian and the English one in any other language`() {
        assertEquals("https://repassylaszlo.hu/tawa/", websiteUrl(AppLocale("hu-HU")))
        assertEquals("https://repassylaszlo.hu/en/tawa/", websiteUrl(AppLocale("en-US")))
        assertEquals("https://repassylaszlo.hu/en/tawa/", websiteUrl(AppLocale("de-DE")))
    }
}
