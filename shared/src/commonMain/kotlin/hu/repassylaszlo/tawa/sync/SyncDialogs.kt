package hu.repassylaszlo.tawa.sync

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import hu.repassylaszlo.tawa.core.ui.platform.rememberTextSharing
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import io.github.alexzhirkevich.qrose.options.QrBrush
import io.github.alexzhirkevich.qrose.options.solid
import io.github.alexzhirkevich.qrose.rememberQrCodePainter

/**
 * The code as a picture for a phone, and as a text for a PC, which cannot scan. While it [isWaiting] for the first
 * device, closing takes the code back, so a click beside the dialog does not do that.
 */
@Composable
internal fun CodeDialog(code: String, onDismiss: () -> Unit, isWaiting: Boolean = false) {
    val send = rememberTextSharing(stringResource(Str.sync_show_code))
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = !isWaiting),
        title = { Text(stringResource(Str.sync_show_code)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                Text(stringResource(Str.sync_code_body))
                if (isWaiting) Text(stringResource(Str.sync_code_keep_open))
                QrCode(code)
                SelectionContainer { Text(code, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(if (isWaiting) Str.action_cancel else Str.timer_close))
            }
        },
        dismissButton = { TextButton(onClick = { send(code) }) { Text(stringResource(Str.sync_copy_code)) } },
    )
}

/** White around it in a dark window too, or the readers would not find it. */
@Composable
private fun QrCode(text: String) {
    val description = stringResource(Str.sync_code_image)
    Image(
        painter = rememberQrCodePainter(text) { colors { dark = QrBrush.solid(Color.Black) } },
        contentDescription = description,
        modifier = Modifier.size(240.dp).background(Color.White).padding(16.dp),
    )
}

@Composable
internal fun EnterCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.sync_enter_code)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(Str.sync_code_label)) },
                supportingText = { Text(stringResource(Str.sync_enter_code_supporting)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(Str.action_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

@Composable
internal fun DisconnectDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.sync_disconnect_title)) },
        text = { Text(stringResource(Str.sync_disconnect_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Str.sync_disconnect)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
