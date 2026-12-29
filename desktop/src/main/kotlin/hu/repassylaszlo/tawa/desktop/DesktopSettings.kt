package hu.repassylaszlo.tawa.desktop

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import hu.repassylaszlo.tawa.core.ui.AppChoices
import hu.repassylaszlo.tawa.core.ui.AppChoicesStore
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.TextSize
import hu.repassylaszlo.tawa.core.ui.ThemeChoice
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

data class DesktopChoices(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** The size of the text, in percent of the standard one. */
    val textSize: Int = TextSize.STANDARD,
    /** Whether a reminder is heard, not only seen. */
    val reminderGong: Boolean = true,
    /** While on, no reminder pops up; Today still asks about each. */
    val paused: Boolean = false,
)

/** The settings only the desktop app has, in the same store as the shared ones. */
class DesktopSettings(private val dataStore: DataStore<Preferences>, private val scope: CoroutineScope) {
    /** Read before the first window is drawn, so that it does not change its look at once. */
    val choices: StateFlow<DesktopChoices> = runBlocking { dataStore.data.first() }.let { first ->
        dataStore.data.map(::choicesOf).stateIn(scope, SharingStarted.Eagerly, choicesOf(first))
    }

    /** The language and the theme are the shared ones, in the same store. */
    private val shared = AppChoicesStore(dataStore, scope)

    fun setLanguage(language: AppLanguage) = shared.setLanguage(language)

    fun setTheme(theme: ThemeChoice) = shared.setTheme(theme)

    fun setTextSize(percent: Int) = shared.setTextSize(percent)

    fun setReminderGong(on: Boolean) = write(REMINDER_GONG, on)

    fun setPaused(on: Boolean) = write(PAUSED, on)

    private fun <T> write(key: Preferences.Key<T>, value: T) {
        scope.launch { dataStore.edit { it[key] = value } }
    }

    companion object {
        private val REMINDER_GONG = booleanPreferencesKey("windows_reminder_gong")
        private val PAUSED = booleanPreferencesKey("windows_reminders_paused")

        /** For the backups. Not the pause: an old backup must not silence the reminders. */
        val KEYS = AppChoices.KEYS + SettingKeys(
            switches = listOf(REMINDER_GONG, SittingSettingsStore.PC_SOUND_KEY),
        )

        private fun choicesOf(stored: Preferences): DesktopChoices {
            val standard = DesktopChoices()
            return DesktopChoices(
                language = AppChoices.languageOf(stored),
                theme = AppChoices.themeOf(stored),
                textSize = AppChoices.textSizeOf(stored),
                reminderGong = stored[REMINDER_GONG] ?: standard.reminderGong,
                paused = stored[PAUSED] ?: standard.paused,
            )
        }
    }
}
