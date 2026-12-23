@file:Suppress("MatchingDeclarationName")

package hu.repassylaszlo.tawa.core.ui.text

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources

/** The texts of [resources], in the language of its configuration. */
class ResourceTexts(private val resources: Resources) : Texts {
    // Without arguments there is no formatting, which would trip on a lone percent sign.
    override fun get(text: Str, vararg args: Any): String =
        if (args.isEmpty()) resources.getString(text.id) else resources.getString(text.id, *args)

    override fun plural(text: Plural, count: Int, vararg args: Any): String =
        resources.getQuantityString(text.id, count, *args)
}

@Composable
actual fun currentTexts(): Texts {
    val resources = LocalResources.current
    return remember(resources, resources.configuration.locales) { ResourceTexts(resources) }
}
