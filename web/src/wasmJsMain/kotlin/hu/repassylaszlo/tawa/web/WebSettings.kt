@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import hu.repassylaszlo.tawa.core.ui.AppChoices
import hu.repassylaszlo.tawa.core.ui.AppChoicesStore
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.TextSize
import hu.repassylaszlo.tawa.core.ui.ThemeChoice
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.Texts
import hu.repassylaszlo.tawa.core.ui.text.ValueTexts
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the page shows: the language and the theme the user picked, and the reminder switches. [reminderGong] and
 * [paused] are the same settings as on the desktop, with the same names, and the pause is kept as well.
 */
data class WebChoices(
    val language: AppLanguage,
    val theme: ThemeChoice,
    /** The size of the text, in percent of the standard one. */
    val textSize: Int = TextSize.STANDARD,
    /** Whether a reminder is heard, not only seen. */
    val reminderGong: Boolean = true,
    /** While on, no reminder pops up; Today still asks about each. */
    val paused: Boolean = false,
)

/**
 * The language and the theme, from the shared store, and the reminder switches. [first] is the stored state, read before
 * the first page is drawn, so that the page does not change its look at once.
 */
class WebSettings(
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope,
    first: Preferences,
) {
    val choices: StateFlow<WebChoices> = dataStore.data
        .map(::choicesOf)
        .stateIn(scope, SharingStarted.Eagerly, choicesOf(first))

    private val shared = AppChoicesStore(dataStore, scope)

    fun setLanguage(language: AppLanguage) = shared.setLanguage(language)

    fun setTheme(theme: ThemeChoice) = shared.setTheme(theme)

    fun setTextSize(percent: Int) = shared.setTextSize(percent)

    fun setReminderGong(on: Boolean) = write(REMINDER_GONG, on)

    fun setPaused(on: Boolean) = write(PAUSED, on)

    private fun <T> write(key: Preferences.Key<T>, value: T) {
        scope.launch { dataStore.edit { it[key] = value } }
    }

    private fun choicesOf(stored: Preferences) = WebChoices(
        language = AppChoices.languageOf(stored),
        theme = AppChoices.themeOf(stored),
        textSize = AppChoices.textSizeOf(stored),
        reminderGong = stored[REMINDER_GONG] ?: true,
        paused = stored[PAUSED] ?: false,
    )

    private companion object {
        // The names of the desktop's settings, so that the two keep the same meaning.
        val REMINDER_GONG = booleanPreferencesKey("windows_reminder_gong")
        val PAUSED = booleanPreferencesKey("windows_reminders_paused")
    }
}

/** The texts of the page: Hungarian or English, as the language says, and for the system the browser's language. */
class WebTexts(private val settings: WebSettings) : TextSource {
    override fun current(): Texts = of(settings.choices.value.language)

    override fun everyLanguage(): List<Texts> = listOf(ValueTexts.ENGLISH, ValueTexts.HUNGARIAN)

    fun of(language: AppLanguage): Texts = textsFor(language.tag)
}

/** The texts that are shown before the settings are read, in the browser's language. */
fun browserTexts(): Texts = textsFor(null)

/** Hungarian for the `hu` tag; a missing tag means the browser's language. Everything else is English. */
private fun textsFor(tag: String?): Texts =
    if ((tag ?: browserLanguage()) == HUNGARIAN) ValueTexts.HUNGARIAN else ValueTexts.ENGLISH

private const val HUNGARIAN = "hu"

/** The first part of the browser's language, such as `hu` for `hu-HU`. */
private fun browserLanguage(): String = navigatorLanguage().substringBefore('-')

private fun navigatorLanguage(): String = js("navigator.language || 'en'")
