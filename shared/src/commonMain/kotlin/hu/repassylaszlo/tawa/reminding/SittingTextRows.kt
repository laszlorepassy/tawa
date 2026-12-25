package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

private const val MAX_TEXT_LENGTH = 4000
private const val TEXT_LINES = 4
private const val PREVIEW_LINES = 2

internal val SittingText.title: Str
    get() = when (this) {
        SittingText.OPENING -> Str.settings_opening
        SittingText.DEDICATION -> Str.settings_dedication
    }

/** Each [SittingText] with its switch and, while that is on, its wording, which every practice shares. */
@Composable
internal fun SittingTextRows(editor: SetupEditor, viewModel: SittingSettingsViewModel = tawaViewModel()) {
    val wordings by viewModel.wordings.collectAsState()
    if (!editor.isGeneral && SittingText.entries.any(editor.setup::shows)) {
        SettingsNote(stringResource(Str.sitting_settings_common_wording))
    }
    SittingText.entries.forEach { text ->
        val isShown = editor.setup.shows(text)
        SettingsSwitchRow(
            title = stringResource(text.title),
            subtitle = stringResource(
                when (text) {
                    SittingText.OPENING -> Str.settings_opening_supporting
                    SittingText.DEDICATION -> Str.settings_dedication_supporting
                },
            ),
            checked = isShown,
            onCheckedChange = { editor.change(SetupChoices.ofText(text, it)) },
            icon = if (text == SittingText.OPENING) TawaIcons.Book else TawaIcons.Heart,
        )
        SettingsRowDivider()
        if (isShown) WordingRow(text, wordings[text]) { viewModel.setWording(text, it) }
    }
}

@Composable
private fun WordingRow(text: SittingText, own: String?, onSave: (String?) -> Unit) {
    var isOpen by rememberSaveable(text) { mutableStateOf(false) }
    val title = stringResource(
        if (text == SittingText.OPENING) Str.settings_opening_text else Str.settings_dedication_text,
    )
    val default = stringResource(text.default)
    SettingsNavigationRow(
        title = title,
        subtitle = preview(own ?: default),
        onClick = { isOpen = true },
        icon = TawaIcons.Pencil,
    )
    SettingsRowDivider()
    if (isOpen) {
        WordingDialog(
            title = title,
            wording = own ?: default,
            default = default,
            onSave = { typed ->
                isOpen = false
                // The traditional one is not kept as the owner's, so it still follows the language.
                onSave(typed.trim().takeIf { it.isNotEmpty() && it != default })
            },
            onDismiss = { isOpen = false },
        )
    }
}

/** The beginning of a long text. */
private fun preview(text: String): String {
    val lines = text.lines().filter { it.isNotBlank() }
    return lines.take(PREVIEW_LINES).joinToString("\n") + if (lines.size > PREVIEW_LINES) "\u2026" else ""
}

@Composable
private fun WordingDialog(
    title: String,
    wording: String,
    default: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf(wording) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(MAX_TEXT_LENGTH) },
                    minLines = TEXT_LINES,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { typed = default }, enabled = typed != default) {
                    Text(stringResource(Str.settings_text_restore))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(typed) }) { Text(stringResource(Str.mala_count_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
