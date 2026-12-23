package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The language and the way back to the presets of the first start. */
@Composable
fun GeneralSectionContent(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenPresets: () -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(Str.settings_language)
    Column {
        SectionHeader(stringResource(Str.settings_general_section_title))
        SettingsNavigationRow(title = title, subtitle = languageLabel(language), onClick = { choosing = true })
        SettingsRowDivider()
        SettingsNavigationRow(
            title = stringResource(Str.presets_title),
            subtitle = stringResource(Str.settings_presets_supporting),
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
        AppLanguage.SYSTEM -> Str.settings_language_system
        AppLanguage.ENGLISH -> Str.settings_language_english
        AppLanguage.HUNGARIAN -> Str.settings_language_hungarian
    },
)
