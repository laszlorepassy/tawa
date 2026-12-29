package hu.repassylaszlo.tawa.core.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.portability.SettingKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** How the app is drawn: the same as the system, or always light or dark. */
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/**
 * The language and the theme the user picks, in the shared store of every platform. The keys keep their old names
 * (`windows_…`), so the settings that are already stored, and the backups made with them, still apply.
 */
object AppChoices {
    val LANGUAGE = stringPreferencesKey("windows_language")
    val THEME = stringPreferencesKey("windows_theme")

    /** A text, so that the backups carry it as they do the others. */
    val TEXT_SIZE = stringPreferencesKey("text_size")

    /** For the backups. */
    val KEYS = SettingKeys(texts = listOf(LANGUAGE, THEME, TEXT_SIZE))

    /** The stored language, or [AppLanguage.SYSTEM] when none is stored or the name is unknown. */
    fun languageOf(stored: Preferences): AppLanguage =
        AppLanguage.entries.find { it.name == stored[LANGUAGE] } ?: AppLanguage.SYSTEM

    /** The stored theme, or [ThemeChoice.SYSTEM] when none is stored or the name is unknown. */
    fun themeOf(stored: Preferences): ThemeChoice =
        ThemeChoice.entries.find { it.name == stored[THEME] } ?: ThemeChoice.SYSTEM

    /** The stored text size in percent, or the standard one. */
    fun textSizeOf(stored: Preferences): Int = TextSize.of(stored[TEXT_SIZE])
}

/** Writes the language, the theme and the text size into the shared store, in the background. */
class AppChoicesStore(private val dataStore: DataStore<Preferences>, private val scope: CoroutineScope) {
    fun setLanguage(language: AppLanguage) = write(AppChoices.LANGUAGE, language.name)

    fun setTheme(theme: ThemeChoice) = write(AppChoices.THEME, theme.name)

    fun setTextSize(percent: Int) = write(AppChoices.TEXT_SIZE, percent.toString())

    private fun write(key: Preferences.Key<String>, value: String) {
        scope.launch { dataStore.edit { it[key] = value } }
    }
}
