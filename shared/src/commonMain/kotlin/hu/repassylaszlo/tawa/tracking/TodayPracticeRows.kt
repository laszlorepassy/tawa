package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType

/** The least height of a row that waits for an answer. */
private val LIVE_ROW_MIN_HEIGHT = 64.dp

/** The least height of an answered row. */
private val DONE_ROW_MIN_HEIGHT = 52.dp

/** The gap between the practice dot and the name. */
private val DOT_TEXT_GAP = 14.dp

/** The gap between the reminder segments and their "4 done · goal: 6" line. */
private val SEGMENTS_TEXT_GAP = 10.dp

/** The expander's chevron glyph inside its 44dp button. */
private val EXPANDER_ICON_SIZE = 20.dp

/** How faint an answered row's dot is. */
private const val DONE_DOT_ALPHA = 0.5f

/** Half a turn: the expander's chevron points up while expanded. */
private const val EXPANDED_CHEVRON_ROTATION = 180f

/** Where an expanded slot line's time starts: under the practice name, not under the dot. */
private val NAME_COLUMN_INSET = ROW_CONTENT_INSET + Dimens.PracticeDot + DOT_TEXT_GAP

/** One practice on Today: its colour, its name, a line below that, and its controls. */
@Composable
fun TodayPracticeRow(
    row: TodayPracticeRow,
    section: TodaySectionKind,
    expanded: Boolean,
    minuteNow: Int,
    actions: SlotActions,
) {
    if (row.slots.size > 1) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MultiSlotHeader(row, section, expanded, minuteNow, actions)
            if (expanded) {
                row.slots.forEach { slot -> SlotRow(row, slot, actions) }
            }
        }
    } else {
        SingleSlotRow(row, row.slots.single(), section, actions)
    }
}

/** A practice with one reminder time: its buttons, or the answer. */
@Composable
private fun SingleSlotRow(
    row: TodayPracticeRow,
    slot: TodaySlot,
    section: TodaySectionKind,
    actions: SlotActions,
) {
    val done = section == TodaySectionKind.DONE
    val answered = slot.status != EntryStatus.UNKNOWN
    var rowModifier = Modifier.fillMaxWidth()
    if (answered) {
        val description = answeredRowDescription(row.practiceName, slot, time = null)
        rowModifier = rowModifier
            .clickable(role = Role.Button, onClick = { actions.onOpenChangeDialog(row, slot) })
            .semantics { contentDescription = description }
    }
    rowModifier = rowModifier
        .heightIn(min = if (done) DONE_ROW_MIN_HEIGHT else LIVE_ROW_MIN_HEIGHT)
        .padding(horizontal = ROW_CONTENT_INSET)
    val timeFormat = rememberTimeOfDayFormat()
    val subtitle = listOfNotNull(
        goalText(row).takeIf { row.goal.type == PracticeType.COUNT },
        if (answered) null else slot.minuteOfDay?.let(timeFormat::format),
    ).takeIf { it.isNotEmpty() }?.joinToString(SUBTITLE_SEPARATOR)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        PracticeDot(row.colorArgb, alpha = if (done) DONE_DOT_ALPHA else 1f)
        Spacer(Modifier.width(DOT_TEXT_GAP))
        // With a long name or large text the buttons move below the name instead of squeezing it.
        FlowRow(
            modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.padding(end = Spacing.sm)) {
                PracticeName(row.practiceName, done) { actions.onOpenPractice(row.practiceId) }
                subtitle?.let { Subtitle(it) }
            }
            // Always at the end edge, where the other rows have theirs.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { SlotTrailing(row, slot, actions) }
        }
    }
}

/**
 * A practice with several reminder times: one segment for each, "4 done · goal: 6 · next HH:MM", and a chevron. A tap
 * anywhere on it opens the times. The goal may be less than the times, so the text names it.
 */
@Composable
private fun MultiSlotHeader(
    row: TodayPracticeRow,
    section: TodaySectionKind,
    expanded: Boolean,
    minuteNow: Int,
    actions: SlotActions,
) {
    val done = section == TodaySectionKind.DONE
    val label = stringResource(if (expanded) Str.today_collapse else Str.today_expand)
    val onToggle = { actions.onToggleExpanded(row.practiceId) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = label, onClick = onToggle)
            .heightIn(min = if (done) DONE_ROW_MIN_HEIGHT else LIVE_ROW_MIN_HEIGHT)
            .padding(horizontal = ROW_CONTENT_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PracticeDot(row.colorArgb, alpha = if (done) DONE_DOT_ALPHA else 1f)
        Spacer(Modifier.width(DOT_TEXT_GAP))
        Column(
            modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PracticeName(row.practiceName, done) { actions.onOpenPractice(row.practiceId) }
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
    }
}

/** "4 done · goal: 6", or "4 malas · goal: 6" for a practice that counts them: today against the daily goal. */
@Composable
private fun goalText(row: TodayPracticeRow): String {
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
 * One reminder time of an opened practice: its buttons, or the answer, which a tap changes. The time comes first in its
 * label, to tell it from its siblings.
 */
@Composable
private fun SlotRow(
    row: TodayPracticeRow,
    slot: TodaySlot,
    actions: SlotActions,
) {
    val timeFormat = rememberTimeOfDayFormat()
    val time = slot.minuteOfDay?.let(timeFormat::format)
    val answered = slot.status != EntryStatus.UNKNOWN
    var rowModifier = Modifier.fillMaxWidth()
    if (answered) {
        val description = answeredRowDescription(row.practiceName, slot, time)
        rowModifier = rowModifier
            .clickable(role = Role.Button, onClick = { actions.onOpenChangeDialog(row, slot) })
            .semantics { contentDescription = description }
    }
    rowModifier = rowModifier
        .heightIn(min = Dimens.MinTouchTarget)
        .padding(start = NAME_COLUMN_INSET, end = ROW_CONTENT_INSET)
    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (time != null) Subtitle(time)
        }
        Spacer(Modifier.width(Spacing.sm))
        SlotTrailing(row, slot, actions)
    }
}

@Composable
private fun SlotTrailing(row: TodayPracticeRow, slot: TodaySlot, actions: SlotActions) {
    if (slot.status == EntryStatus.UNKNOWN) {
        val malas = MalaButtons(
            onAddOne = { actions.onAddMala(row, slot) },
            onType = { actions.onAnswer(row, slot, InAppEntryStatus.COMPLETED) },
        ).takeIf { row.goal.type == PracticeType.COUNT }
        TodayAnswerButtons(row.practiceName, actions.startSitting(row, slot), malas) { status ->
            actions.onAnswer(row, slot, status)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            slot.value?.takeIf { row.goal.type == PracticeType.COUNT }?.let { malas ->
                Subtitle(malas.toString())
                Spacer(Modifier.width(Spacing.sm))
            }
            // Inset so the glyph sits under the centre of where a ✓ button would be, not at the edge.
            AnsweredStatusRow(status = slot.status, modifier = Modifier.padding(end = Spacing.sm))
        }
    }
}

/** The name; paler once the practice is settled. */
/** It opens the page of the practice. */
@Composable
private fun PracticeName(name: String, done: Boolean, onOpen: () -> Unit) {
    Text(
        name,
        Modifier.clickable(role = Role.Button, onClick = onOpen),
        style = MaterialTheme.typography.bodyLarge,
        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun Subtitle(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private const val SUBTITLE_SEPARATOR = " · "
