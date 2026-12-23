package hu.repassylaszlo.tawa.reminding

import android.app.AlarmManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.LifecycleResumeEffect
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.TimerLengthField
import hu.repassylaszlo.tawa.tracking.ExactAlarmBanner

/** The Timer screen: the running sitting, or the length and Start of a free one. */
@Composable
fun TimerRoute(viewModel: SittingViewModel) {
    val running by viewModel.running.collectAsState()
    val recordedFor by viewModel.recordedFor.collectAsState()
    val unassigned by viewModel.unassigned.collectAsState()
    val practices by viewModel.timedPractices.collectAsState()
    TimerScreen(running, recordedFor, onStart = viewModel::startFree, onStop = viewModel::stop) {
        if (!canScheduleExactAlarms()) ExactAlarmBanner()
        if (practices?.isEmpty() == true) {
            unassigned.firstOrNull()?.let { WaitingSitting(it.minutes, onDrop = { viewModel.assign(null) }) }
        }
    }
}

/** Read again whenever the screen comes back, as from the system's settings. */
@Composable
private fun canScheduleExactAlarms(): Boolean {
    val alarms = LocalContext.current.getSystemService(AlarmManager::class.java)
    var allowed by remember { mutableStateOf(alarms.canScheduleExactAlarms()) }
    LifecycleResumeEffect(alarms) {
        allowed = alarms.canScheduleExactAlarms()
        onPauseOrDispose {}
    }
    return allowed
}

/** A sitting there is no practice for yet; with one added, [SittingQuestion] asks about it. */
@Composable
internal fun WaitingSitting(minutes: Int, onDrop: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.timer_waiting_sitting, minutes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onDrop) { Text(stringResource(R.string.sitting_question_none)) }
    }
}

/** [notices] come above the length of the next sitting. */
@Composable
fun TimerScreen(
    running: Sitting?,
    recordedFor: String?,
    onStart: (Int) -> Unit,
    onStop: () -> Unit,
    notices: @Composable () -> Unit = {},
) {
    var minutes by rememberSaveable { mutableIntStateOf(DEFAULT_TIMER_MINUTES) }
    Scaffold(topBar = { MenuTopBar(stringResource(R.string.menu_timer)) }) { padding ->
        if (running != null) {
            KeepScreenOn()
            Countdown(running.endAt, onLeave = onStop, modifier = Modifier.padding(padding), name = running.name)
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
                recordedFor?.let { name ->
                    Text(
                        text = stringResource(R.string.timer_recorded_for, name),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(countdownText(minutes), style = MaterialTheme.typography.displayLarge)
                TimerLengthField(minutes) { minutes = it }
                PrimaryPillButton(stringResource(R.string.timer_start), onClick = { onStart(minutes) })
            }
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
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
        title = { Text(stringResource(R.string.sitting_question_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sitting_question_body, minutes))
                practices.forEach { practice ->
                    TextButton(onClick = { onAnswer(practice.id) }) { Text(practice.name) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAnswer(null) }) { Text(stringResource(R.string.sitting_question_none)) }
        },
    )
}
