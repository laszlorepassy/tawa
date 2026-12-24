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
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel

/**
 * Container: the sitting's Settings section. Turning the switch on without the system's Do Not Disturb access
 * opens the screen that grants it.
 */
@Composable
fun SittingSection(viewModel: SittingSettingsViewModel = tawaViewModel()) {
    val context = LocalContext.current
    val wanted by viewModel.doNotDisturb.collectAsState()
    var hasAccess by remember { mutableStateOf(SittingDnd.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = SittingDnd.hasAccess(context) }
    val signal by viewModel.signal.collectAsState()
    SittingSectionContent(
        signal = signal,
        onSelectSignal = viewModel::setSignal,
        doNotDisturb = wanted && hasAccess,
        onDoNotDisturbChange = { enabled ->
            viewModel.setDoNotDisturb(enabled)
            if (enabled && !hasAccess) openAccessSettings(context)
        },
        course = {
            if (signal.chimes) SittingSoundRows(viewModel)
            SittingCourseRows(viewModel)
        },
    )
}

/** Presentational half of [SittingSection]. */
@Composable
fun SittingSectionContent(
    signal: SittingSignal,
    onSelectSignal: (SittingSignal) -> Unit,
    doNotDisturb: Boolean,
    onDoNotDisturbChange: (Boolean) -> Unit,
    course: @Composable () -> Unit = {},
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_sitting_signal)
    Column {
        SectionHeader(stringResource(R.string.settings_sitting_section_title))
        SettingsNavigationRow(title = title, subtitle = signalLabel(signal), onClick = { choosing = true })
        SettingsRowDivider()
        course()
        SettingsSwitchRow(
            title = stringResource(R.string.settings_sitting_dnd_toggle),
            subtitle = stringResource(R.string.settings_sitting_dnd_toggle_supporting),
            checked = doNotDisturb,
            onCheckedChange = onDoNotDisturbChange,
        )
        SettingsRowDivider()
    }
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = SittingSignal.entries.map { it to signalLabel(it) },
            selected = signal,
            onSelect = {
                choosing = false
                onSelectSignal(it)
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
