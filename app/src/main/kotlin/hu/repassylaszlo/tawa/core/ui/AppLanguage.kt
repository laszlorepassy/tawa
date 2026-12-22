package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.R
import java.util.Locale
import javax.inject.Inject

private const val PREFERENCES = "language"
private const val KEY_TAG = "tag"

/** The languages the app has texts in; [SYSTEM] follows the phone, and is English on any other language. */
enum class AppLanguage(internal val tag: String?) { SYSTEM(null), ENGLISH("en"), HUNGARIAN("hu") }

/** The choice made in Settings. `SharedPreferences`, because `attachBaseContext` cannot wait for a flow. */
var Context.appLanguage: AppLanguage
    get() {
        val tag = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(KEY_TAG, null)
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
    }
    set(language) = getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit { putString(KEY_TAG, language.tag) }

/**
 * This context with its resources in [language]. Every Activity wraps its base context in it, and every
 * notification takes its texts from it, because those are written with the application's own context.
 */
fun Context.localized(language: AppLanguage = appLanguage): Context {
    val tag = language.tag ?: return this
    val configuration = Configuration()
    configuration.setLocale(Locale.forLanguageTag(tag))
    return createConfigurationContext(configuration)
}

val Context.appLocale: Locale get() = Locale.forLanguageTag(getString(R.string.app_locale_tag))

/** [Context.appLocale] for a composable. */
@Composable
fun appLocale(): Locale = Locale.forLanguageTag(stringResource(R.string.app_locale_tag))

/** [Context.appLocale] for a class without a context. */
class LanguageLocale @Inject constructor(@param:ApplicationContext private val context: Context) {
    fun current(): Locale = context.localized().appLocale
}
