package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The rows of the sitting's Settings section that are the same on every system. */
@Composable
fun SittingCourseRows(viewModel: SittingSettingsViewModel = tawaViewModel()) {
    val preparation by viewModel.preparationSeconds.collectAsState()
    val interval by viewModel.intervalGong.collectAsState()
    Column {
        ChoiceRow(
            title = stringResource(Str.settings_sitting_preparation),
            options = PREPARATION_SECONDS.map { it to preparationLabel(it) },
            selected = preparation,
            onSelect = viewModel::setPreparationSeconds,
        )
        ChoiceRow(
            title = stringResource(Str.settings_sitting_interval),
            options = IntervalGong.entries.map { it to intervalLabel(it) },
            selected = interval,
            onSelect = viewModel::setIntervalGong,
        )
        SittingTextRows(viewModel)
    }
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val label = options.first { it.first == selected }.second
    SettingsNavigationRow(title = title, subtitle = label, onClick = { choosing = true })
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
