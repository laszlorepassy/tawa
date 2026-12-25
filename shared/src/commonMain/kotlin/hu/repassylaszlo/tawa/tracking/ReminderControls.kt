package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSheet
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private val PAUSED_BAR_HEIGHT = 48.dp

/** What the reminders have of their own on this system: the [switches] of their sheet, and the pause. */
class ReminderControls(
    val isPaused: @Composable () -> Boolean,
    val onResume: () -> Unit,
    val switches: @Composable () -> Unit,
)

/** Behind the three dots of the Reminders screen: its switches, then the [items] that lead to the practices. */
@Composable
internal fun ReminderSheet(controls: ReminderControls, items: List<MoreItem>, onClose: () -> Unit) =
    SettingsSheet(stringResource(Str.menu_reminders), onClose) {
        controls.switches()
        items.forEach { item ->
            SettingsNavigationRow(item.label, onClick = {
                onClose()
                item.onClick()
            })
            SettingsRowDivider()
        }
    }

/** While the reminders are paused; a tap anywhere on it ends that. */
@Composable
internal fun PausedBar(controls: ReminderControls) {
    if (!controls.isPaused()) return
    Surface(
        onClick = controls.onResume,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            Modifier.heightIn(min = PAUSED_BAR_HEIGHT).padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TawaIcons.Pause, contentDescription = null, modifier = Modifier.padding(end = Spacing.md))
            Text(stringResource(Str.today_paused), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
