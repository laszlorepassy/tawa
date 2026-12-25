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
import androidx.compose.ui.graphics.vector.ImageVector
import hu.repassylaszlo.tawa.core.ui.component.SettingsHeader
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
        SettingsHeader(stringResource(Str.sitting_settings_signal))
        signal()
        SettingsHeader(stringResource(Str.sitting_settings_course))
        SittingCourseRows(viewModel)
        SettingsHeader(stringResource(Str.sitting_settings_texts))
        SittingTextRows(viewModel)
        if (phone != null) {
            SettingsHeader(stringResource(Str.sitting_settings_phone))
            phone()
        }
    }
}

/** The way to [SittingSettingsContent] from the Settings screen. */
@Composable
fun SittingSettingsRow(onOpen: () -> Unit) {
    Column {
        SettingsHeader(stringResource(Str.settings_sitting_section_title))
        SettingsNavigationRow(
            title = stringResource(Str.sitting_settings),
            subtitle = stringResource(Str.sitting_settings_supporting),
            onClick = onOpen,
        )
        SettingsRowDivider()
    }
}

@Composable
private fun SittingCourseRows(viewModel: SittingSettingsViewModel) {
    val preparation by viewModel.preparationSeconds.collectAsState()
    val interval by viewModel.intervalGong.collectAsState()
    Column {
        ChoiceRow(
            title = stringResource(Str.settings_sitting_preparation),
            options = PREPARATION_SECONDS.map { it to preparationLabel(it) },
            selected = preparation,
            onSelect = viewModel::setPreparationSeconds,
            icon = TawaIcons.Hourglass,
        )
        ChoiceRow(
            title = stringResource(Str.settings_sitting_interval),
            options = IntervalGong.entries.map { it to intervalLabel(it) },
            selected = interval,
            onSelect = viewModel::setIntervalGong,
            icon = TawaIcons.Gong,
        )
    }
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: ImageVector,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val label = options.first { it.first == selected }.second
    SettingsNavigationRow(title = title, subtitle = label, onClick = { choosing = true }, icon = icon)
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = options,
            selected = selected,
            onSelect = {
                choosing = false
                onSelect(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun preparationLabel(seconds: Int): String = when (seconds) {
    0 -> stringResource(Str.settings_off)
    else -> stringResource(Str.settings_sitting_preparation_value, seconds)
}

@Composable
private fun intervalLabel(interval: IntervalGong): String = when (interval) {
    IntervalGong.OFF -> stringResource(Str.settings_off)
    IntervalGong.HALFWAY -> stringResource(Str.settings_sitting_interval_halfway)
    else -> stringResource(Str.settings_sitting_interval_every, checkNotNull(interval.everyMinutes))
}
