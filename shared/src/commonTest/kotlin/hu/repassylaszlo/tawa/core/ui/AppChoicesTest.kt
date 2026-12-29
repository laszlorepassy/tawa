package hu.repassylaszlo.tawa.core.ui

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals

class AppChoicesTest {
    @Test
    fun `the keys keep the names of the settings already stored`() {
        assertEquals("windows_language", AppChoices.LANGUAGE.name)
        assertEquals("windows_theme", AppChoices.THEME.name)
        assertEquals(listOf(AppChoices.LANGUAGE, AppChoices.THEME, AppChoices.TEXT_SIZE), AppChoices.KEYS.texts)
    }

    @Test
    fun `nothing stored gives the defaults`() {
        assertEquals(AppLanguage.SYSTEM, AppChoices.languageOf(emptyPreferences()))
        assertEquals(ThemeChoice.SYSTEM, AppChoices.themeOf(emptyPreferences()))
    }

    @Test
    fun `a stored choice is read, an unknown one gives the default`() {
        val stored = mutablePreferencesOf(AppChoices.LANGUAGE to "HUNGARIAN", AppChoices.THEME to "DARK")
        assertEquals(AppLanguage.HUNGARIAN, AppChoices.languageOf(stored))
        assertEquals(ThemeChoice.DARK, AppChoices.themeOf(stored))

        val unknown = mutablePreferencesOf(stringPreferencesKey("windows_theme") to "PURPLE")
        assertEquals(ThemeChoice.SYSTEM, AppChoices.themeOf(unknown))
    }
}
