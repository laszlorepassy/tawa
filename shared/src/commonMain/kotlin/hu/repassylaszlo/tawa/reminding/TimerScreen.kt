package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.tracking.ExactAlarmNotice

/** The Timer screen: the running sitting, the one that has just ended, or the setting up of a free one. */
@Composable
fun TimerRoute(
    viewModel: SittingViewModel,
    onLeaveReminderSitting: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val openText by viewModel.openText.collectAsState()
    val running by viewModel.running.collectAsState()
    val outcome by viewModel.outcome.collectAsState()
    val unassigned by viewModel.unassigned.collectAsState()
    val practices by viewModel.timedPractices.collectAsState()
    val minutes by viewModel.minutes.collectAsState()
    val practiceId by viewModel.practiceId.collectAsState()
    val actions = TimerActions(
        onStart = viewModel::startFree,
        onMinutes = viewModel::choose,
        onPractice = viewModel::choosePractice,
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
        onOpenSettings = onOpenSettings,
    )
    val choice = TimerChoice(minutes, practiceId, practices.orEmpty())
    val reading = SittingReading(viewModel.texts.words(), openText, viewModel::open)
    val sets by viewModel.sets.collectAsState()
    val usedSet by viewModel.usedSet.collectAsState(null)
    val saved = SavedSets(sets, usedSet, viewModel::use, viewModel::saveSet, viewModel::deleteSet)
    TimerScreen(running, outcome, actions, choice, reading, saved) {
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
    val onStart: () -> Unit = {},
    val onMinutes: (Int) -> Unit = {},
    val onPractice: (Long?) -> Unit = {},
    val onStop: () -> Unit = {},
    val onNote: (SittingOutcome, String) -> Unit = { _, _ -> },
    val onClose: () -> Unit = {},
    val onAddOvertime: (SittingOutcome, Int) -> Unit = { _, _ -> },
    val onOpenSettings: () -> Unit = {},
)

/** [notices] come above the next sitting. */
@Suppress("LongParameterList")
@Composable
fun TimerScreen(
    running: Sitting?,
    outcome: SittingOutcome?,
    actions: TimerActions,
    choice: TimerChoice = TimerChoice(),
    reading: SittingReading = SittingReading(),
    saved: SavedSets = SavedSets(),
    notices: @Composable () -> Unit = {},
) {
    val isIdle = running == null && outcome == null
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_timer)) {
                // What is changed during a sitting would only count for the next one.
                if (isIdle) TimerMenu(choice, saved, actions.onOpenSettings)
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        if (running != null) {
            KeepScreenOn()
            Countdown(running.endAt, running.minutes, actions.onStop, modifier, running.name, reading)
        } else if (outcome != null) {
            val dedication = reading.words.dedication
            SittingDone(outcome, actions.onNote, actions.onClose, modifier, actions.onAddOvertime, dedication)
        } else {
            TimerSetup(choice, actions, modifier, saved, notices)
        }
    }
}

@Composable
private fun TimerMenu(choice: TimerChoice, saved: SavedSets, onOpenSettings: () -> Unit) {
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var isDeleting by rememberSaveable { mutableStateOf(false) }
    MoreButton(
        listOfNotNull(
            MoreItem(stringResource(Str.sitting_settings), onClick = onOpenSettings),
            MoreItem(stringResource(Str.sitting_set_save)) { isSaving = true },
            MoreItem(stringResource(Str.sitting_set_delete)) { isDeleting = true }.takeIf { saved.sets.isNotEmpty() },
        ),
    )
    if (isSaving) {
        val practice = choice.practices.find { it.id == choice.practiceId }?.name
        val length = stringResource(Str.minutes_value, choice.minutes)
        SaveSetDialog(saved, listOfNotNull(practice, length).joinToString(", "), onClose = { isSaving = false })
    }
    if (isDeleting) DeleteSetDialog(saved, onClose = { isDeleting = false })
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
