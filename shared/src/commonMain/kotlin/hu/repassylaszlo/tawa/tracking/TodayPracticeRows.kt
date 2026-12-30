package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.component.practiceRow
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType

/** The least height of a practice. */
private val ROW_MIN_HEIGHT = 64.dp

/** The gap between the practice dot and the name. */
private val DOT_TEXT_GAP = 14.dp

/** The gap between the reminder segments and their "4 done · goal: 6" line. */
private val SEGMENTS_TEXT_GAP = 10.dp

/** The expander's chevron glyph inside its 44dp button. */
private val EXPANDER_ICON_SIZE = 20.dp

/** Half a turn: the expander's chevron points up while expanded. */
private const val EXPANDED_CHEVRON_ROTATION = 180f

/** Where an expanded slot line's time starts: under the practice name, not under the dot. */
private val NAME_COLUMN_INSET = ROW_CONTENT_INSET + Dimens.PracticeDot + DOT_TEXT_GAP

/**
 * One practice on Today: its colour, its name, a line below that, and what has become of it: pale green with a tick
 * once its goal is met. A tap opens the page of the practice, where it is done. It cannot be done there for a past day,
 * so on one a tap is for the answer, as a long press always is.
 */
@Composable
fun TodayPracticeRow(row: TodayPracticeRow, expanded: Boolean, minuteNow: Int, actions: SlotActions) {
    if (row.slots.size > 1) {
        Column(modifier = Modifier.fillMaxWidth().practiceRow(row.goalMet)) {
            MultiSlotHeader(row, expanded, minuteNow, actions)
            if (expanded) {
                row.slots.forEach { slot -> SlotRow(row, slot, actions) }
            }
        }
    } else {
        SingleSlotRow(row, row.slots.single(), actions)
    }
}

/** A practice with one reminder time. */
@Composable
private fun SingleSlotRow(row: TodayPracticeRow, slot: TodaySlot, actions: SlotActions) {
    val timeFormat = rememberTimeOfDayFormat()
    val subtitle = listOfNotNull(
        goalText(row).takeIf {
            row.week != null || row.goal.type == PracticeType.COUNT || row.goal.target > 1
        },
        slot.minuteOfDay?.takeIf { slot.status == EntryStatus.UNKNOWN }?.let(timeFormat::format),
    ).takeIf { it.isNotEmpty() }?.joinToString(SUBTITLE_SEPARATOR)
    val change = { actions.onOpenChangeDialog(row, slot) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .practiceRow(row.goalMet)
            .practiceTaps(row, actions, stringResource(Str.today_answer_by_hand), change)
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = ROW_CONTENT_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeDot(row.colorArgb)
        Spacer(Modifier.width(DOT_TEXT_GAP))
        Column(Modifier.weight(1f).padding(vertical = Spacing.sm)) {
            PracticeName(row.practiceName)
            subtitle?.let { Subtitle(it) }
        }
        RowMark(row)
    }
}

/** A tap opens the practice, or does [onAnswer] on a past day; a long press does [onAnswer], named [answerLabel]. */
@Composable
private fun Modifier.practiceTaps(
    row: TodayPracticeRow,
    actions: SlotActions,
    answerLabel: String,
    onAnswer: () -> Unit,
): Modifier = combinedClickable(
    onClickLabel = if (actions.isPastDay) answerLabel else stringResource(Str.today_open_practice),
    role = Role.Button,
    onLongClickLabel = answerLabel,
    onLongClick = onAnswer,
    onClick = { if (actions.isPastDay) onAnswer() else actions.onOpenPractice(row.practiceId) },
)

/** A tick once the goal is met, a quiet dash where every answer is a "No" or a skip, and nothing until then. */
@Composable
private fun RowMark(row: TodayPracticeRow) {
    val mark = when {
        row.goalMet -> EntryStatus.COMPLETED
        row.slots.all { it.status == EntryStatus.MISSED || it.status == EntryStatus.SKIPPED } -> row.slots.last().status
        else -> return
    }
    AnsweredStatusRow(mark, Modifier.padding(start = Spacing.sm))
}

/**
 * A practice with several reminder times: one segment for each, "4 done · goal: 6 · next HH:MM", and a chevron that
 * opens the times. The goal may be less than the times, so the text names it.
 */
@Composable
private fun MultiSlotHeader(row: TodayPracticeRow, expanded: Boolean, minuteNow: Int, actions: SlotActions) {
    val label = stringResource(if (expanded) Str.today_collapse else Str.today_expand)
    val onToggle = { actions.onToggleExpanded(row.practiceId) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .practiceTaps(row, actions, label, onToggle)
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = ROW_CONTENT_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeDot(row.colorArgb)
        Spacer(Modifier.width(DOT_TEXT_GAP))
        Column(
            modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PracticeName(row.practiceName)
            ReminderSummary(row, minuteNow)
        }
        Spacer(Modifier.width(Spacing.sm))
        IconButton(
            onClick = onToggle,
            modifier = Modifier.size(Dimens.CompactIconButton),
        ) {
            Icon(
                TawaIcons.ChevronDown,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(EXPANDER_ICON_SIZE)
                    .rotate(if (expanded) EXPANDED_CHEVRON_ROTATION else 0f),
            )
        }
        RowMark(row)
    }
}

/**
 * "4 done · goal: 6", or "4 malas · goal: 6" for a practice that counts them: today against the daily goal. With a
 * weekly goal "2 / 3 this week".
 */
@Composable
private fun goalText(row: TodayPracticeRow): String {
    row.week?.let { return stringResource(Str.week_progress, it.done, it.target) }
    val text = when (row.goal.type) {
        PracticeType.TIMED, PracticeType.UNTIMED -> Str.today_goal_progress
        PracticeType.COUNT -> Str.today_goal_progress_malas
    }
    return stringResource(text, row.done, row.goal.target)
}

@Composable
private fun ReminderSummary(row: TodayPracticeRow, minuteNow: Int) {
    val progress = reminderProgress(row, minuteNow)
    val timeFormat = rememberTimeOfDayFormat()
    val goal = goalText(row)
    val text = progress.nextMinuteOfDay?.let { minute ->
        stringResource(Str.today_goal_progress_next, goal, timeFormat.format(minute))
    } ?: goal
    val spoken = "${stringResource(dayStatusLabel(row.dayStatus))}, $text"
    // With many reminders the segments fill the line: the text then moves below them, and past the full
    // width the segments themselves narrow.
    FlowRow(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(SEGMENTS_TEXT_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ReminderSegments(row.slots)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One reminder time of an opened practice, with its answer if it has one. A tap answers it or changes that. The time
 * comes first in its label, to tell it from its siblings.
 */
@Composable
private fun SlotRow(row: TodayPracticeRow, slot: TodaySlot, actions: SlotActions) {
    val timeFormat = rememberTimeOfDayFormat()
    val time = slot.minuteOfDay?.let(timeFormat::format)
    val description = answeredRowDescription(row.practiceName, slot, time)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = { actions.onOpenChangeDialog(row, slot) })
            .semantics { contentDescription = description }
            .heightIn(min = Dimens.MinTouchTarget)
            .padding(start = NAME_COLUMN_INSET, end = ROW_CONTENT_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (time != null) Subtitle(time)
        }
        slot.value?.takeIf { row.goal.type == PracticeType.COUNT }?.let { malas -> Subtitle(malas.toString()) }
        if (slot.status != EntryStatus.UNKNOWN) AnsweredStatusRow(slot.status, Modifier.padding(start = Spacing.sm))
    }
}

@Composable
private fun PracticeName(name: String) = Text(name, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Subtitle(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val SUBTITLE_SEPARATOR = " · "
