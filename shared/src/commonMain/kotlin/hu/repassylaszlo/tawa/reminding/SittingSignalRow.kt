package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The row of the start and end signal, and the dialog that chooses it: chime, vibration, or both. */
@Composable
fun SittingSignalRow(signal: SittingSignal, onSelect: (SittingSignal) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(Str.settings_sitting_signal)
    SettingsNavigationRow(
        title = title,
        subtitle = sittingSignalLabel(signal),
        onClick = { choosing = true },
        icon = TawaIcons.Bell,
    )
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = SittingSignal.entries.map { it to sittingSignalLabel(it) },
            selected = signal,
            onSelect = {
                choosing = false
                onSelect(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

/** The name of a [SittingSignal] as it is shown. */
@Composable
fun sittingSignalLabel(signal: SittingSignal): String = stringResource(
    when (signal) {
        SittingSignal.CHIME -> Str.settings_sitting_signal_chime
        SittingSignal.VIBRATION -> Str.settings_sitting_signal_vibration
        SittingSignal.CHIME_AND_VIBRATION -> Str.settings_sitting_signal_both
    },
)
