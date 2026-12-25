package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The settings of the sittings, as the three dots of the Timer screen and the row in Settings open them. [signal] and,
 * on a phone, [phone] are what each system has its own of.
 */
@Composable
fun SittingSettingsContent(
    viewModel: SittingSettingsViewModel = tawaViewModel(),
    phone: (@Composable () -> Unit)? = null,
    signal: @Composable () -> Unit,
) {
    Column {
        Text(
            stringResource(Str.sitting_settings_applies),
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionHeader(stringResource(Str.sitting_settings_signal))
        signal()
        IntervalGongRow(viewModel)
        SectionHeader(stringResource(Str.sitting_settings_texts))
        SittingTextRows(viewModel)
        if (phone != null) {
            SectionHeader(stringResource(Str.sitting_settings_phone))
            phone()
        }
    }
}

/** The way to [SittingSettingsContent] from the Settings screen. */
@Composable
fun SittingSettingsRow(onOpen: () -> Unit) {
    Column {
        SectionHeader(stringResource(Str.settings_sitting_section_title))
        SettingsNavigationRow(
            title = stringResource(Str.sitting_settings),
            subtitle = stringResource(Str.sitting_settings_supporting),
            onClick = onOpen,
        )
        SettingsRowDivider()
    }
}

@Composable
private fun IntervalGongRow(viewModel: SittingSettingsViewModel) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val interval by viewModel.intervalGong.collectAsState()
    SettingsNavigationRow(
        title = stringResource(Str.settings_sitting_interval),
        subtitle = intervalLabel(interval),
        onClick = { choosing = true },
        icon = TawaIcons.Gong,
    )
    SettingsRowDivider()
    if (choosing) IntervalGongDialog(viewModel, onClose = { choosing = false })
}

@Composable
internal fun IntervalGongDialog(viewModel: SittingSettingsViewModel, onClose: () -> Unit) {
    val interval by viewModel.intervalGong.collectAsState()
    SingleChoiceDialog(
        title = stringResource(Str.settings_sitting_interval),
        options = IntervalGong.entries.map { it to intervalLabel(it) },
        selected = interval,
        onSelect = {
            onClose()
            viewModel.setIntervalGong(it)
        },
        onDismiss = onClose,
    )
}

@Composable
internal fun intervalLabel(interval: IntervalGong): String = when (interval) {
    IntervalGong.OFF -> stringResource(Str.settings_off)
    IntervalGong.HALFWAY -> stringResource(Str.settings_sitting_interval_halfway)
    else -> stringResource(Str.settings_sitting_interval_every, checkNotNull(interval.everyMinutes))
}
