package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import javax.inject.Inject

/** The languages the app has texts in; [SYSTEM] follows the device, and is English on any other language. */
enum class AppLanguage(val tag: String?) { SYSTEM(null), ENGLISH("en"), HUNGARIAN("hu") }

/** The locale of the texts on screen. */
@Composable
fun appLocale(): AppLocale = currentTexts().locale

/** [appLocale] for a class outside a composition. */
class LanguageLocale @Inject constructor(private val texts: TextSource) {
    fun current(): AppLocale = texts.current().locale
}
