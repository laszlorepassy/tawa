package hu.repassylaszlo.tawa.practice

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.component.PageCard
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.ProgressLine
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.tracking.TodayPracticeRow

/** Today of a practice that is only done or not done. */
@Composable
internal fun DoneTodayCard(
    row: TodayPracticeRow,
    onFinish: (TodayPracticeRow) -> Unit,
    onTakeBack: (TodayPracticeRow) -> Unit,
) = PageCard {
    Text(stringResource(Str.practice_on_this_day, doneText(row)), style = MaterialTheme.typography.headlineSmall)
    if (row.goal.target > 1) ProgressLine(row.done.toFloat() / row.goal.target)
    PrimaryPillButton(stringResource(Str.practice_finish), onClick = { onFinish(row) }, enabled = !row.settled)
    if (row.done > 0) TextButton(onClick = { onTakeBack(row) }) { Text(stringResource(Str.mantras_undo)) }
}

/** "done", "not yet done", or with more to do in a day "1 / 3". */
@Composable
private fun doneText(row: TodayPracticeRow?): String = when {
    row != null && row.goal.target > 1 -> "${row.done} / ${row.goal.target}"
    row != null && row.done > 0 -> stringResource(Str.practice_done)
    else -> stringResource(Str.practice_not_done)
}

/** The same with the day: "Today: done". */
@Composable
internal fun doneTodayText(row: TodayPracticeRow?): String = stringResource(Str.practice_today, doneText(row))
