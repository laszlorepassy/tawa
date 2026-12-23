package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val TYPING_PAUSE_MILLIS = 500L
private val MARK_SIZE = 72.dp

/**
 * What is left on the screen of a sitting that has ended: that it is recorded, and room for a note about it. The
 * note is kept as it is typed, so no way of leaving the screen loses it.
 */
@Composable
fun SittingDone(
    outcome: SittingOutcome,
    onNote: (SittingOutcome, String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!outcome.interrupted) {
            Icon(TawaIcons.Check, null, Modifier.size(MARK_SIZE), tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            text = stringResource(if (outcome.interrupted) Str.sitting_stopped else Str.sitting_done),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        val length = stringResource(Str.minutes_value, outcome.minutes)
        Text(
            text = stringResource(Str.timer_recorded_for, "${outcome.name}, $length"),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // Another sitting begins with its own note.
        key(outcome.copy(note = null)) { NoteField(outcome.note.orEmpty()) { onNote(outcome, it) } }
        PrimaryPillButton(stringResource(Str.timer_close), onClick = onClose)
    }
}

@Composable
private fun NoteField(kept: String, onNote: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(kept) }
    val latestKept by rememberUpdatedState(kept)
    val latestOnNote by rememberUpdatedState(onNote)
    val keep = { if (text.trim() != latestKept) latestOnNote(text) }
    LaunchedEffect(text) {
        delay(TYPING_PAUSE_MILLIS)
        keep()
    }
    DisposableEffect(Unit) { onDispose { keep() } }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(stringResource(Str.sitting_note)) },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
