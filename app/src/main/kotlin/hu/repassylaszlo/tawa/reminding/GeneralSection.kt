package hu.repassylaszlo.tawa.reminding

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import hu.repassylaszlo.tawa.core.ui.appLanguage

/** The [GeneralSectionContent] of the phone. */
@Composable
fun GeneralSection(onOpenPresets: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    GeneralSectionContent(
        language = context.appLanguage,
        onSelectLanguage = {
            context.appLanguage = it
            // The Activity takes its language when it is created.
            activity?.recreate()
        },
        onOpenPresets = onOpenPresets,
    )
}
