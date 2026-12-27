package hu.repassylaszlo.tawa.core.ui.text

import kotlin.test.Test
import kotlin.test.assertEquals

class ValueTextsTest {
    @Test
    fun `each language gives its own texts`() {
        assertEquals("en-US", ValueTexts.ENGLISH.get(Str.app_locale_tag))
        assertEquals("hu-HU", ValueTexts.HUNGARIAN.get(Str.app_locale_tag))
        assertEquals("Appearance", ValueTexts.ENGLISH.get(Str.settings_theme))
        assertEquals("Megjelenés", ValueTexts.HUNGARIAN.get(Str.settings_theme))
    }

    @Test
    fun `the theme names are the ones the choice shows`() {
        assertEquals("Light", ValueTexts.ENGLISH.get(Str.settings_theme_light))
        assertEquals("Sötét", ValueTexts.HUNGARIAN.get(Str.settings_theme_dark))
        assertEquals("Mint a rendszeré", ValueTexts.HUNGARIAN.get(Str.settings_theme_system))
    }

    @Test
    fun `a text Hungarian does not have comes from English`() {
        assertEquals("English", ValueTexts.HUNGARIAN.get(Str.settings_language_english))
    }
}
