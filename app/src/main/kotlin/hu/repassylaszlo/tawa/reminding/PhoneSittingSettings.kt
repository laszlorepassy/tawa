package hu.repassylaszlo.tawa.reminding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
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

/** The phone's own signal. It is never silent. */
fun phoneSignal() = SignalSettings(
    chosen = { signalLabel(it.signal) },
    rows = { editor ->
        SignalRow(editor.setup.signal, onSelect = { editor.change(SetupChoices(signal = it)) })
        if (editor.setup.signal.chimes) SittingSoundRows(editor)
    },
    doNotDisturb = DoNotDisturbSetting(isOn = { isDoNotDisturbOn() }, row = { DoNotDisturbRow() }),
)

/** Wanted, and the system lets the app do it. */
@Composable
private fun isDoNotDisturbOn(viewModel: SittingSettingsViewModel = tawaViewModel()): Boolean {
    val context = LocalContext.current
    val wanted by viewModel.doNotDisturb.collectAsState()
    var hasAccess by remember { mutableStateOf(SittingDnd.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = SittingDnd.hasAccess(context) }
    return wanted && hasAccess
}

/** Turning Do Not Disturb on without the system's access opens the screen that grants it. */
@Composable
private fun DoNotDisturbRow(viewModel: SittingSettingsViewModel = tawaViewModel()) {
    val context = LocalContext.current
    SettingsSwitchRow(
        title = stringResource(R.string.settings_sitting_dnd_toggle),
        subtitle = stringResource(R.string.settings_sitting_dnd_toggle_supporting),
        checked = isDoNotDisturbOn(),
        onCheckedChange = { enabled ->
            viewModel.setDoNotDisturb(enabled)
            if (enabled && !SittingDnd.hasAccess(context)) openAccessSettings(context)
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
