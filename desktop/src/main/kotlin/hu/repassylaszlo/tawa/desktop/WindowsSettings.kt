package hu.repassylaszlo.tawa.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.GeneralSectionContent
import hu.repassylaszlo.tawa.reminding.SettingsScreen
import hu.repassylaszlo.tawa.reminding.SittingCourseRows
import hu.repassylaszlo.tawa.reminding.SittingSoundRows
import hu.repassylaszlo.tawa.sync.SyncSection
import hu.repassylaszlo.tawa.update.UpdateCheckRow

/** The Settings screen with the sections of the PC. */
@Composable
fun WindowsSettingsScreen(
    settings: DesktopSettings,
    autostart: Autostart,
    onQuit: (() -> Unit)?,
    onOpenPresets: () -> Unit,
) {
    val choices by settings.choices.collectAsState()
    SettingsScreen(
        general = {
            Column {
                GeneralSectionContent(choices.language, settings::setLanguage, onOpenPresets)
                ThemeRow(choices.theme, settings::setTheme)
                UpdateCheckRow()
                WindowsSection(choices, settings, autostart)
                if (onQuit != null) QuitRow(onQuit)
            }
        },
        sitting = { SittingSection(choices, settings) },
        sync = { SyncSection() },
    )
}

@Composable
private fun ThemeRow(theme: ThemeChoice, onSelect: (ThemeChoice) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val title = ownTexts().theme
    SettingsNavigationRow(title = title, subtitle = themeLabel(theme), onClick = { choosing = true })
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = ThemeChoice.entries.map { it to themeLabel(it) },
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
private fun themeLabel(theme: ThemeChoice): String = when (theme) {
    ThemeChoice.SYSTEM -> ownTexts().themeSystem
    ThemeChoice.LIGHT -> ownTexts().themeLight
    ThemeChoice.DARK -> ownTexts().themeDark
}

@Composable
private fun WindowsSection(choices: DesktopChoices, settings: DesktopSettings, autostart: Autostart) {
    val texts = ownTexts()
    SectionHeader(texts.windowsSection)
    if (autostart.isAvailable) {
        // The system's own settings can turn it off too, so it is read each time the screen opens.
        var starts by remember { mutableStateOf(autostart.isOn()) }
        SettingsSwitchRow(
            title = texts.autostart,
            subtitle = texts.autostartSupporting,
            checked = starts,
            onCheckedChange = {
                autostart.set(it)
                starts = autostart.isOn()
            },
        )
        SettingsRowDivider()
    }
    SettingsSwitchRow(
        title = texts.pause,
        subtitle = texts.pauseSupporting,
        checked = choices.paused,
        onCheckedChange = settings::setPaused,
    )
    SettingsRowDivider()
    SettingsSwitchRow(
        title = texts.reminderGong,
        subtitle = texts.reminderGongSupporting,
        checked = choices.reminderGong,
        onCheckedChange = settings::setReminderGong,
    )
    SettingsRowDivider()
}

/** Where the desktop has no place for the tray icon. */
@Composable
private fun QuitRow(onQuit: () -> Unit) {
    SettingsNavigationRow(title = ownTexts().quit, subtitle = ownTexts().quitSupporting, onClick = onQuit)
    SettingsRowDivider()
}

@Composable
private fun SittingSection(choices: DesktopChoices, settings: DesktopSettings) {
    val texts = ownTexts()
    Column {
        SectionHeader(stringResource(Str.settings_sitting_section_title))
        SettingsSwitchRow(
            title = texts.sittingGong,
            subtitle = texts.sittingGongSupporting,
            checked = choices.sittingGong,
            onCheckedChange = settings::setSittingGong,
        )
        SettingsRowDivider()
        if (choices.sittingGong) SittingSoundRows()
        SittingCourseRows()
    }
}
