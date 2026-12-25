package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.Practice

/** The timer: the running sitting, or the one that has just ended until it is closed. */
@Composable
fun TimerRoute(viewModel: SittingViewModel) {
    val openText by viewModel.openText.collectAsState()
    val running by viewModel.running.collectAsState()
    val outcome by viewModel.outcome.collectAsState()
    val actions = TimerActions(
        onStop = viewModel::stop,
        onNote = viewModel::keepNote,
        onAddOvertime = viewModel::addOvertime,
        onClose = viewModel::closeOutcome,
        onCount = viewModel::countIn,
    )
    TimerScreen(running, outcome, actions, SittingReading(viewModel.words(), openText, viewModel::open))
}

/** [TimerScreen]'s callbacks. [onClose] leaves the ended sitting. */
data class TimerActions(
    val onStop: () -> Unit = {},
    val onNote: (SittingOutcome, String) -> Unit = { _, _ -> },
    val onClose: () -> Unit = {},
    val onAddOvertime: (SittingOutcome, Int) -> Unit = { _, _ -> },
    val onCount: (SittingOutcome) -> Unit = {},
)

@Composable
fun TimerScreen(
    running: Sitting?,
    outcome: SittingOutcome?,
    actions: TimerActions,
    reading: SittingReading = SittingReading(),
) = Scaffold { padding ->
    val modifier = Modifier.padding(padding)
    if (running != null) {
        KeepScreenOn()
        Countdown(running.endAt, running.minutes, actions.onStop, modifier, running.name, reading)
    } else if (outcome != null) {
        SittingDone(
            outcome, actions.onNote, actions.onClose, modifier, actions.onAddOvertime, reading.words.dedication,
            actions.onCount,
        )
    }
}

/**
 * Asks which practice an ended sitting was that an earlier version began without one. Only an answer closes it: a tap
 * beside the dialog must not lose the sitting.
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
