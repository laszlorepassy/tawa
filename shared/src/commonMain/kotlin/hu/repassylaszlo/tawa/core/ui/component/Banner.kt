package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * One notice, without its button if there is no [action]; it can be closed if there is an [onDismiss]. The buttons are
 * on a line of their own: beside them, a narrow phone or large text would leave the message only a few letters.
 */
@Composable
fun Banner(message: String, action: String?, onDismiss: (() -> Unit)? = null, onAction: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    ) {
        Column(Modifier.padding(start = Spacing.lg, top = Spacing.lg, end = Spacing.sm, bottom = Spacing.xs)) {
            Text(
                message,
                modifier = Modifier.padding(end = Spacing.sm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.align(Alignment.End)) {
                if (onDismiss != null) {
                    TextButton(onClick = onDismiss) { Text(stringResource(Str.action_dismiss)) }
                }
                if (action != null) TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}
