package hu.repassylaszlo.tawa.core.ui

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.portability.SettingKeys

/** How the app is drawn: the same as the system, or always light or dark. */
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/**
 * The language and the theme the user picks, in the shared store of every platform. The keys keep their old names
 * (`windows_…`), so the settings that are already stored, and the backups made with them, still apply.
 */
object AppChoices {
    val LANGUAGE = stringPreferencesKey("windows_language")
    val THEME = stringPreferencesKey("windows_theme")

    /** For the backups. */
    val KEYS = SettingKeys(texts = listOf(LANGUAGE, THEME))

    /** The stored language, or [AppLanguage.SYSTEM] when none is stored or the name is unknown. */
    fun languageOf(stored: Preferences): AppLanguage =
        AppLanguage.entries.find { it.name == stored[LANGUAGE] } ?: AppLanguage.SYSTEM

    /** The stored theme, or [ThemeChoice.SYSTEM] when none is stored or the name is unknown. */
    fun themeOf(stored: Preferences): ThemeChoice =
        ThemeChoice.entries.find { it.name == stored[THEME] } ?: ThemeChoice.SYSTEM
}
