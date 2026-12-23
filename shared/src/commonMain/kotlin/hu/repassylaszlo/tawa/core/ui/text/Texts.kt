package hu.repassylaszlo.tawa.core.ui.text

import androidx.compose.runtime.Composable
import java.util.Locale

/**
 * The app's texts in one language. [Str] and [Plural] are made from `androidMain/res/values/strings.xml` when the
 * project is built; both apps read their texts from that file and its Hungarian counterpart.
 */
interface Texts {
    fun get(text: Str, vararg args: Any): String

    fun plural(text: Plural, count: Int, vararg args: Any): String

    /** The locale dates and numbers are written in. */
    val locale: Locale get() = Locale.forLanguageTag(get(Str.app_locale_tag))
}

/** The [Texts] of a class that has no composition to take them from. */
interface TextSource {
    /** In the language the app is shown in, which can change while it runs. */
    fun current(): Texts

    fun everyLanguage(): List<Texts>
}

/** The [Texts] of this composition. */
@Composable
expect fun currentTexts(): Texts

@Composable
fun stringResource(text: Str, vararg args: Any): String = currentTexts().get(text, *args)

@Composable
fun pluralStringResource(text: Plural, count: Int, vararg args: Any): String =
    currentTexts().plural(text, count, *args)
