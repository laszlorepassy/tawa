package hu.repassylaszlo.tawa.reminding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel

/**
 * [SittingSettingsContent] with what only the phone has: vibration and Do Not Disturb. Turning that on without the
 * system's access opens the screen that grants it.
 */
@Composable
fun PhoneSittingSettings(viewModel: SittingSettingsViewModel = tawaViewModel()) {
    SittingSettingsContent(
        viewModel,
        phone = { DoNotDisturbRow(viewModel) },
        signal = { PhoneSignalRows(viewModel) },
    )
}

/** The phone's own signal, for the timer. It is never silent. */
fun phoneSignal() = SignalSettings(
    chosen = {
        val signal by tawaViewModel<SittingSettingsViewModel>().signal.collectAsState()
        signalLabel(signal)
    },
    rows = { PhoneSignalRows(tawaViewModel()) },
)

@Composable
private fun PhoneSignalRows(viewModel: SittingSettingsViewModel) {
    val signal by viewModel.signal.collectAsState()
    Column {
        SignalRow(signal, onSelect = viewModel::setSignal)
        if (signal.chimes) SittingSoundRows(viewModel)
    }
}

@Composable
private fun DoNotDisturbRow(viewModel: SittingSettingsViewModel) {
    val context = LocalContext.current
    val wanted by viewModel.doNotDisturb.collectAsState()
    var hasAccess by remember { mutableStateOf(SittingDnd.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = SittingDnd.hasAccess(context) }
    SettingsSwitchRow(
        title = stringResource(R.string.settings_sitting_dnd_toggle),
        subtitle = stringResource(R.string.settings_sitting_dnd_toggle_supporting),
        checked = wanted && hasAccess,
        onCheckedChange = { enabled ->
            viewModel.setDoNotDisturb(enabled)
            if (enabled && !hasAccess) openAccessSettings(context)
        },
        icon = TawaIcons.Moon,
    )
    SettingsRowDivider()
}

@Composable
private fun SignalRow(signal: SittingSignal, onSelect: (SittingSignal) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_sitting_signal)
    SettingsNavigationRow(
        title = title,
        subtitle = signalLabel(signal),
        onClick = { choosing = true },
        icon = TawaIcons.Bell,
    )
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = SittingSignal.entries.map { it to signalLabel(it) },
            selected = signal,
            onSelect = {
                choosing = false
                onSelect(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun signalLabel(signal: SittingSignal): String = stringResource(
    when (signal) {
        SittingSignal.CHIME -> R.string.settings_sitting_signal_chime
        SittingSignal.VIBRATION -> R.string.settings_sitting_signal_vibration
        SittingSignal.CHIME_AND_VIBRATION -> R.string.settings_sitting_signal_both
    },
)

/** A device without the screen leaves the switch off. */
private fun openAccessSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        return
    }
}
