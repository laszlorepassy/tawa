@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import hu.repassylaszlo.tawa.core.ui.AppChoices
import hu.repassylaszlo.tawa.core.ui.AppChoicesStore
import hu.repassylaszlo.tawa.core.ui.AppLanguage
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

/** What the page shows: the language and the theme the user picked. */
data class WebChoices(val language: AppLanguage, val theme: ThemeChoice)

/**
 * The language and the theme, from the shared store. [first] is the stored state, read before the first page is drawn,
 * so that the page does not change its look at once.
 */
class WebSettings(dataStore: DataStore<Preferences>, scope: CoroutineScope, first: Preferences) {
    val choices: StateFlow<WebChoices> = dataStore.data
        .map(::choicesOf)
        .stateIn(scope, SharingStarted.Eagerly, choicesOf(first))

    private val shared = AppChoicesStore(dataStore, scope)

    fun setLanguage(language: AppLanguage) = shared.setLanguage(language)

    fun setTheme(theme: ThemeChoice) = shared.setTheme(theme)

    private fun choicesOf(stored: Preferences) = WebChoices(AppChoices.languageOf(stored), AppChoices.themeOf(stored))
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
