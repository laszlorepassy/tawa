package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** All that is heard of a sitting: its start and end, and the gong between them. */
@Composable
internal fun SignalRows(editor: SetupEditor, signal: SignalSettings) {
    signal.rows(editor)
    IntervalGongRow(editor)
}

@Composable
internal fun SettingsNote(text: String) = Text(
    text,
    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun IntervalGongRow(editor: SetupEditor) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val interval = editor.setup.intervalGong
    SettingsNavigationRow(
        title = stringResource(Str.settings_sitting_interval),
        subtitle = intervalLabel(interval),
        onClick = { choosing = true },
        icon = TawaIcons.Gong,
    )
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = stringResource(Str.settings_sitting_interval),
            options = IntervalGong.entries.map { it to intervalLabel(it) },
            selected = interval,
            onSelect = {
                choosing = false
                editor.change(SetupChoices(intervalGong = it))
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
internal fun intervalLabel(interval: IntervalGong): String = when (interval) {
    IntervalGong.OFF -> stringResource(Str.settings_off)
    IntervalGong.HALFWAY -> stringResource(Str.settings_sitting_interval_halfway)
    else -> stringResource(Str.settings_sitting_interval_every, checkNotNull(interval.everyMinutes))
}
