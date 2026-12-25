package hu.repassylaszlo.tawa.desktop

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.portability.SettingKeys
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class DesktopChoices(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** Whether a reminder is heard, not only seen. */
    val reminderGong: Boolean = true,
    /** Whether the start and the end of a sitting are heard. */
    val sittingGong: Boolean = true,
    /** While on, no reminder pops up; Today still asks about each. */
    val paused: Boolean = false,
)

/** The settings only the desktop app has, in the same store as the shared ones. */
class DesktopSettings(private val dataStore: DataStore<Preferences>, private val scope: CoroutineScope) {
    /** Read before the first window is drawn, so that it does not change its look at once. */
    val choices: StateFlow<DesktopChoices> = runBlocking { dataStore.data.first() }.let { first ->
        dataStore.data.map(::choicesOf).stateIn(scope, SharingStarted.Eagerly, choicesOf(first))
    }

    fun setLanguage(language: AppLanguage) = write(LANGUAGE, language.name)

    fun setTheme(theme: ThemeChoice) = write(THEME, theme.name)

    fun setReminderGong(on: Boolean) = write(REMINDER_GONG, on)

    fun setSittingGong(on: Boolean) = write(SITTING_GONG, on)

    fun setPaused(on: Boolean) = write(PAUSED, on)

    private fun <T> write(key: Preferences.Key<T>, value: T) {
        scope.launch { dataStore.edit { it[key] = value } }
    }

    companion object {
        private val LANGUAGE = stringPreferencesKey("windows_language")
        private val THEME = stringPreferencesKey("windows_theme")
        private val REMINDER_GONG = booleanPreferencesKey("windows_reminder_gong")
        private val SITTING_GONG = SittingSettingsStore.PC_SOUND_KEY
        private val PAUSED = booleanPreferencesKey("windows_reminders_paused")

        /** For the backups. Not the pause: an old backup must not silence the reminders. */
        val KEYS = SettingKeys(switches = listOf(REMINDER_GONG, SITTING_GONG), texts = listOf(LANGUAGE, THEME))

        private fun choicesOf(stored: Preferences): DesktopChoices {
            val standard = DesktopChoices()
            return DesktopChoices(
                language = AppLanguage.entries.find { it.name == stored[LANGUAGE] } ?: standard.language,
                theme = ThemeChoice.entries.find { it.name == stored[THEME] } ?: standard.theme,
                reminderGong = stored[REMINDER_GONG] ?: standard.reminderGong,
                sittingGong = stored[SITTING_GONG] ?: standard.sittingGong,
                paused = stored[PAUSED] ?: standard.paused,
            )
        }
    }
}
