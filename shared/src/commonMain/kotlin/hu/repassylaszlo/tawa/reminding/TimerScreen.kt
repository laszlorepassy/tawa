package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.TimerLengthField
import hu.repassylaszlo.tawa.tracking.ExactAlarmNotice

/** The Timer screen: the running sitting, the one that has just ended, or the length and Start of a free one. */
@Composable
fun TimerRoute(viewModel: SittingViewModel, onLeaveReminderSitting: () -> Unit = {}) {
    val running by viewModel.running.collectAsState()
    val outcome by viewModel.outcome.collectAsState()
    val unassigned by viewModel.unassigned.collectAsState()
    val practices by viewModel.timedPractices.collectAsState()
    val actions = TimerActions(
        onStart = viewModel::startFree,
        onStop = {
            // Under a minute nothing is recorded, so there is no ended screen to close.
            val leaves = running?.let { it.slot != null && it.interruptedNow() == null } == true
            viewModel.stop()
            if (leaves) onLeaveReminderSitting()
        },
        onNote = viewModel::keepNote,
        onAddOvertime = viewModel::addOvertime,
        onClose = {
            val leaves = outcome?.fromReminder == true
            viewModel.closeOutcome()
            if (leaves) onLeaveReminderSitting()
        },
    )
    TimerScreen(running, outcome, actions, viewModel.lastMinutes, viewModel.texts.words()) {
        ExactAlarmNotice()
        if (practices?.isEmpty() == true) {
            unassigned.firstOrNull()?.let { WaitingSitting(it.minutes, onDrop = { viewModel.assign(null) }) }
        }
    }
}

/** A sitting there is no practice for yet; with one added, [SittingQuestion] asks about it. */
@Composable
fun WaitingSitting(minutes: Int, onDrop: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(Str.timer_waiting_sitting, minutes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onDrop) { Text(stringResource(Str.sitting_question_none)) }
    }
}

/** [TimerScreen]'s callbacks. [onClose] leaves the ended sitting. */
data class TimerActions(
    val onStart: (Int) -> Unit = {},
    val onStop: () -> Unit = {},
    val onNote: (SittingOutcome, String) -> Unit = { _, _ -> },
    val onClose: () -> Unit = {},
    val onAddOvertime: (SittingOutcome, Int) -> Unit = { _, _ -> },
)

/** [notices] come above the length of the next sitting. */
@Suppress("LongParameterList")
@Composable
fun TimerScreen(
    running: Sitting?,
    outcome: SittingOutcome?,
    actions: TimerActions,
    lastMinutes: Int = DEFAULT_TIMER_MINUTES,
    words: SittingWords = SittingWords(),
    notices: @Composable () -> Unit = {},
) {
    var minutes by rememberSaveable(lastMinutes) { mutableIntStateOf(lastMinutes) }
    Scaffold(topBar = { MenuTopBar(stringResource(Str.menu_timer)) }) { padding ->
        if (running != null) {
            KeepScreenOn()
            Countdown(
                running.endAt, running.minutes, actions.onStop, Modifier.padding(padding), running.name,
                running.opening(words.opening),
            )
        } else if (outcome != null) {
            SittingDone(
                outcome, actions.onNote, actions.onClose, Modifier.padding(padding), actions.onAddOvertime,
                words.dedication,
            )
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                notices()
                CountdownRing(1f, countdownText(minutes), Modifier.sizeIn(maxWidth = RING_SIZE).aspectRatio(1f))
                TimerLengthField(minutes) { minutes = it }
                PrimaryPillButton(stringResource(Str.timer_start), onClick = { actions.onStart(minutes) })
            }
        }
    }
}

/**
 * Asks which practice an ended free sitting was. Only an answer closes it: a tap beside the dialog must not
 * lose the sitting.
 */
@Composable
fun SittingQuestion(viewModel: SittingViewModel) {
    val unassigned by viewModel.unassigned.collectAsState()
    val practices by viewModel.timedPractices.collectAsState()
    val choices = practices.orEmpty()
    val sitting = unassigned.firstOrNull()
    if (sitting != null && choices.isNotEmpty()) SittingQuestionDialog(sitting.minutes, choices, viewModel::assign)
}

@Composable
fun SittingQuestionDialog(minutes: Int, practices: List<Practice>, onAnswer: (Long?) -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(Str.sitting_question_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(Str.sitting_question_body, minutes))
                practices.forEach { practice ->
                    TextButton(onClick = { onAnswer(practice.id) }) { Text(practice.name) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAnswer(null) }) { Text(stringResource(Str.sitting_question_none)) }
        },
    )
}
