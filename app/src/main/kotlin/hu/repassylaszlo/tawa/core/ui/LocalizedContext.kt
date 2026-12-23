package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.ResourceTexts
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.Texts
import java.util.Locale
import javax.inject.Inject

private const val PREFERENCES = "language"
private const val KEY_TAG = "tag"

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

/** The texts of the app's resources, for what is written with the application's own context. */
class AndroidTextSource @Inject constructor(@param:ApplicationContext private val context: Context) : TextSource {
    private val everyLanguage by lazy {
        AppLanguage.entries.filter { it != AppLanguage.SYSTEM }.map { ResourceTexts(context.localized(it).resources) }
    }

    override fun current(): Texts = ResourceTexts(context.localized().resources)

    override fun everyLanguage(): List<Texts> = everyLanguage
}
