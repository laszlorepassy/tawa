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
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow

/**
 * Container: the sitting's Settings section. Turning the switch on without the system's Do Not Disturb access
 * opens the screen that grants it.
 */
@Composable
fun SittingSection(viewModel: SittingSettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val wanted by viewModel.doNotDisturb.collectAsState()
    var hasAccess by remember { mutableStateOf(SittingDnd.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = SittingDnd.hasAccess(context) }
    SittingSectionContent(
        doNotDisturb = wanted && hasAccess,
        onDoNotDisturbChange = { enabled ->
            viewModel.setDoNotDisturb(enabled)
            if (enabled && !hasAccess) openAccessSettings(context)
        },
    )
}

/** Presentational: a heading and one switch row. */
@Composable
fun SittingSectionContent(doNotDisturb: Boolean, onDoNotDisturbChange: (Boolean) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.settings_sitting_section_title))
        SettingsSwitchRow(
            title = stringResource(R.string.settings_sitting_dnd_toggle),
            subtitle = stringResource(R.string.settings_sitting_dnd_toggle_supporting),
            checked = doNotDisturb,
            onCheckedChange = onDoNotDisturbChange,
        )
        SettingsRowDivider()
    }
}

/** A device without the screen leaves the switch off. */
private fun openAccessSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        return
    }
}
