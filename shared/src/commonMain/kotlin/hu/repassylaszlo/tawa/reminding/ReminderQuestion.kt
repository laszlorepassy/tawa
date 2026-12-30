package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.tracking.MalaCountDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the platform shows after a "Yes": the timer, the malas question, or nothing more. */
enum class AfterYes {
    SITTING_STARTED,
    ASK_MALAS,
    COMPLETED,

    /** The "Yes" took the reminder down, but its sitting could not be started: the reminder is gone, nothing began. */
    NOT_STARTED,
}

/**
 * The question of one reminder, and what its three answers do; the same on every platform. [takeDown] takes the
 * reminder off the screen, the notification or the pop-up, and leaves it open on the Reminders screen.
 */
class ReminderQuestion(
    private val answers: ReminderAnswering,
    private val takeDown: (Long) -> Unit,
) {
    /**
     * "Yes". A mantra practice asks for its malas first, so the reminder stays until they are given. A timed one starts
     * its sitting, which answers the reminder at its end.
     */
    suspend fun yes(notice: Notice): AfterYes {
        if (notice.practiceType == PracticeType.COUNT) return AfterYes.ASK_MALAS
        // At once, so that a second tap cannot start it again.
        takeDown(notice.occurrenceId)
        return if (notice.practiceType == PracticeType.UNTIMED) {
            answers.complete(notice.occurrenceId)
            AfterYes.COMPLETED
        } else if (answers.startSitting(notice.occurrenceId)) {
            AfterYes.SITTING_STARTED
        } else {
            AfterYes.NOT_STARTED
        }
    }

    /** The malas of a mantra practice, after a "Yes". */
    suspend fun malas(notice: Notice, malas: Int) {
        takeDown(notice.occurrenceId)
        answers.recordMalas(notice.occurrenceId, malas)
    }

    /** "No": releases the time. */
    suspend fun no(notice: Notice) {
        takeDown(notice.occurrenceId)
        answers.decline(notice.occurrenceId)
    }

    /** "Later": the reminder stays open on the Reminders screen. */
    fun later(notice: Notice) = takeDown(notice.occurrenceId)
}

/** The label of "Yes": "Begin" for a timed practice, "Yes" for the others. */
private val Notice.yesText: Str
    get() = if (practiceType == PracticeType.TIMED) Str.timer_begin else Str.notification_action_yes

/** The three answers in one row: "Later", "No", and "Yes" (or "Begin" for a timed practice). */
@Composable
fun ReminderAnswerRow(
    notice: Notice,
    onYes: () -> Unit,
    onNo: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Where the three do not fit side by side, a button moves to a second line instead of breaking its word.
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onLater) { AnswerText(Str.notification_action_later) }
        OutlinedButton(onClick = onNo) { AnswerText(Str.notification_action_no) }
        Button(onClick = onYes) { AnswerText(notice.yesText) }
    }
}

@Composable
private fun AnswerText(text: Str) = Text(stringResource(text), maxLines = 1, softWrap = false)

/**
 * The question of one reminder, over the app. After a "Yes" of a mantra practice it asks for the malas. [onAnswered]
 * after an answer that takes the reminder away; [onSitting] before it after a "Yes" that started a sitting, so that its
 * timer can be opened; [onClosed] when it is only closed, which leaves the reminder open.
 *
 * The answer runs in [scope], which must outlive this dialog: an answer takes the reminder off the screen at once, and
 * the caller may then leave this dialog out of the composition, which would cancel a scope of its own and stop the
 * sitting before it starts.
 */
@Composable
fun ReminderQuestionDialog(
    notice: Notice,
    question: ReminderQuestion,
    onAnswered: () -> Unit,
    onClosed: () -> Unit,
    onSitting: () -> Unit = {},
    scope: CoroutineScope = rememberCoroutineScope(),
) {
    var asksMalas by remember(notice.occurrenceId) { mutableStateOf(false) }
    if (asksMalas) {
        MalaCountDialog(
            practiceName = notice.practiceName,
            initial = null,
            onConfirm = { malas -> scope.launch { question.malas(notice, malas); onAnswered() } },
            onDismiss = onClosed,
        )
    } else {
        AlertDialog(
            onDismissRequest = onClosed,
            title = { Text(notice.practiceName) },
            text = {
                ReminderAnswerRow(
                    notice,
                    onYes = {
                        scope.launch {
                            when (question.yes(notice)) {
                                AfterYes.ASK_MALAS -> asksMalas = true
                                AfterYes.SITTING_STARTED -> {
                                    onSitting()
                                    onAnswered()
                                }
                                AfterYes.COMPLETED, AfterYes.NOT_STARTED -> onAnswered()
                            }
                        }
                    },
                    onNo = { scope.launch { question.no(notice); onAnswered() } },
                    onLater = { question.later(notice); onAnswered() },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {},
        )
    }
}
