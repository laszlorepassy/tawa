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
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.GeneralSectionContent
import hu.repassylaszlo.tawa.reminding.SettingsScreen
import hu.repassylaszlo.tawa.reminding.SetupChoices
import hu.repassylaszlo.tawa.reminding.SetupEditor
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingSoundRows
import hu.repassylaszlo.tawa.tracking.ReminderControls
import hu.repassylaszlo.tawa.update.UpdateCheckRow

/** The Settings screen with the sections of the PC. */
@Composable
fun WindowsSettingsScreen(
    settings: DesktopSettings,
    autostart: Autostart,
    onQuit: (() -> Unit)?,
    onOpenSittings: () -> Unit,
) {
    val choices by settings.choices.collectAsState()
    SettingsScreen(
        onOpenSittings = onOpenSittings,
        general = {
            Column {
                GeneralSectionContent(choices.language, settings::setLanguage)
                ThemeRow(choices.theme, settings::setTheme)
                UpdateCheckRow()
                if (autostart.isAvailable) WindowsSection(autostart)
                if (onQuit != null) QuitRow(onQuit)
            }
        },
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
private fun WindowsSection(autostart: Autostart) {
    val texts = ownTexts()
    SectionHeader(texts.windowsSection)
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

/** Where the desktop has no place for the tray icon. */
@Composable
private fun QuitRow(onQuit: () -> Unit) {
    SettingsNavigationRow(title = ownTexts().quit, subtitle = ownTexts().quitSupporting, onClick = onQuit)
    SettingsRowDivider()
}

/** The pause and the sound, behind the three dots of the Reminders screen. */
fun reminderControls(settings: DesktopSettings) = ReminderControls(
    isPaused = { settings.choices.collectAsState().value.paused },
    onResume = { settings.setPaused(false) },
    switches = { ReminderSwitches(settings) },
)

@Composable
private fun ReminderSwitches(settings: DesktopSettings) {
    val choices by settings.choices.collectAsState()
    val texts = ownTexts()
    SettingsSwitchRow(texts.pauseSwitch, choices.paused, settings::setPaused, icon = TawaIcons.Pause)
    SettingsRowDivider()
    SettingsSwitchRow(texts.reminderGong, choices.reminderGong, settings::setReminderGong, icon = TawaIcons.Gong)
    SettingsRowDivider()
}

/** The PC's own signal: it can only be heard. */
fun gongSettings() = SignalSettings(
    chosen = { setup -> stringResource(Str.settings_on).takeIf { setup.isHeardOnPc } },
    rows = { SittingGongRows(it) },
)

@Composable
private fun SittingGongRows(editor: SetupEditor) {
    val texts = ownTexts()
    val isOn = editor.setup.isHeardOnPc
    Column {
        SettingsSwitchRow(
            title = texts.sittingGong,
            subtitle = texts.sittingGongSupporting,
            checked = isOn,
            onCheckedChange = { editor.change(SetupChoices(isHeardOnPc = it)) },
            icon = TawaIcons.Bell,
        )
        SettingsRowDivider()
        if (isOn) SittingSoundRows(editor)
    }
}
