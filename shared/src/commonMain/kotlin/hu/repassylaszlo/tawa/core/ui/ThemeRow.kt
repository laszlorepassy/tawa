package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/**
 * The theme, as a row that opens the choice. [systemLabel] is what the system's own choice is called on this platform,
 * for [ThemeChoice.SYSTEM].
 */
@Composable
fun ThemeRow(theme: ThemeChoice, systemLabel: String, onSelect: (ThemeChoice) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val title = stringResource(Str.settings_theme)
    SettingsNavigationRow(title = title, subtitle = themeLabel(theme, systemLabel), onClick = { choosing = true })
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = ThemeChoice.entries.map { it to themeLabel(it, systemLabel) },
            selected = theme,
            onSelect = {
                choosing = false
                onSelect(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun themeLabel(theme: ThemeChoice, systemLabel: String): String = when (theme) {
    ThemeChoice.SYSTEM -> systemLabel
    ThemeChoice.LIGHT -> stringResource(Str.settings_theme_light)
    ThemeChoice.DARK -> stringResource(Str.settings_theme_dark)
}
