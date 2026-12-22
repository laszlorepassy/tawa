package hu.repassylaszlo.tawa.reminding

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.appLanguage
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog

/** The language and the way back to the presets of the first start. */
@Composable
internal fun GeneralSection(onOpenPresets: () -> Unit) {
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

/** Presentational half of [GeneralSection]. */
@Composable
internal fun GeneralSectionContent(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenPresets: () -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_language)
    Column {
        SectionHeader(stringResource(R.string.settings_general_section_title))
        SettingsNavigationRow(title = title, subtitle = languageLabel(language), onClick = { choosing = true })
        SettingsRowDivider()
        SettingsNavigationRow(
            title = stringResource(R.string.presets_title),
            subtitle = stringResource(R.string.settings_presets_supporting),
            onClick = onOpenPresets,
        )
        SettingsRowDivider()
    }
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = AppLanguage.entries.map { it to languageLabel(it) },
            selected = language,
            onSelect = {
                choosing = false
                if (it != language) onSelectLanguage(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

/** Each language under its own name, so it can be found from any other. */
@Composable
private fun languageLabel(language: AppLanguage): String = stringResource(
    when (language) {
        AppLanguage.SYSTEM -> R.string.settings_language_system
        AppLanguage.ENGLISH -> R.string.settings_language_english
        AppLanguage.HUNGARIAN -> R.string.settings_language_hungarian
    },
)
