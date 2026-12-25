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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.tracking.NOTE_MIN_LINES
import kotlinx.coroutines.delay

private const val TYPING_PAUSE_MILLIS = 500L
private const val TICK_MILLIS = 250L
private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60
private const val MAX_OVERTIME_MILLIS = 2 * 60 * 60 * MILLIS_PER_SECOND
private val MARK_SIZE = 72.dp

/**
 * What is left on the screen of a sitting that has ended: that it is recorded, the [dedication] if any, and room
 * for a note about it. One that was stopped can still be counted, with [onCount]. The note is kept as it is typed, so
 * no way of leaving the screen loses it. One on the free timer has only its length and the [dedication].
 */
@Suppress("LongParameterList")
@Composable
fun SittingDone(
    outcome: SittingOutcome,
    onNote: (SittingOutcome, String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onAddOvertime: (SittingOutcome, Int) -> Unit = { _, _ -> },
    dedication: String? = null,
    onCount: (SittingOutcome) -> Unit = {},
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
        if (outcome.interrupted) {
            Text(
                text = stringResource(Str.sitting_stopped),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                imageVector = TawaIcons.Check,
                contentDescription = stringResource(Str.sitting_done),
                modifier = Modifier.size(MARK_SIZE),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        val length = stringResource(Str.minutes_value, outcome.minutes)
        Text(
            text = if (outcome.isFree) length else stringResource(Str.timer_recorded_for, "${outcome.name}, $length"),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (outcome.interrupted && outcome.slotId < 0) StoppedCounts { onCount(outcome) }
        dedication?.let { SittingWordsText(it) }
        outcome.overtimeSince?.let { since -> key(since) { Overtime(since) { onAddOvertime(outcome, it) } } }
        // Another sitting begins with its own note; one that is counted in goes on with what is typed.
        if (!outcome.isFree) {
            key(outcome.practiceId, outcome.date, outcome.countedFrom ?: outcome.slotId) {
                NoteField(outcome.note.orEmpty()) { onNote(outcome, it) }
            }
        }
        PrimaryPillButton(stringResource(Str.timer_close), onClick = onClose)
    }
}

/** That a stopped sitting is not part of the daily goal, and the button that makes it one. */
@Composable
private fun StoppedCounts(onCount: () -> Unit) {
    Text(
        text = stringResource(Str.sitting_stopped_counts),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    OutlinedButton(onClick = onCount) { Text(stringResource(Str.sitting_count_in)) }
}

/**
 * The time sat on after the end, counting up, and the button that adds its whole minutes to the sitting. It counts with
 * the screen off too, so it does not keep that on.
 */
@Composable
private fun Overtime(since: Long, onAdd: (Int) -> Unit) {
    var over by remember { mutableLongStateOf(elapsedMillis() - since) }
    LaunchedEffect(Unit) {
        while (over < MAX_OVERTIME_MILLIS) {
            delay(TICK_MILLIS)
            over = elapsedMillis() - since
        }
    }
    // Left open for hours, the screen is not a sitting any more.
    if (over >= MAX_OVERTIME_MILLIS) return
    val seconds = (over / MILLIS_PER_SECOND).coerceAtLeast(0L)
    val minutes = (seconds / SECONDS_PER_MINUTE).toInt()
    Text(
        text = "+" + clockText(seconds),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = { onAdd(minutes) }, enabled = minutes > 0) {
        Text(stringResource(Str.sitting_add_overtime, minutes))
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
        minLines = NOTE_MIN_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
