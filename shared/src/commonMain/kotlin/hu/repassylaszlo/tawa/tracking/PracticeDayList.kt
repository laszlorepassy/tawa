package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate

private const val SEPARATOR = " · "

/** What corrects a practice on a day; `null` when it cannot be corrected. */
typealias ChangeOfDay = (LocalDate, PracticeOfDay) -> (() -> Unit)?

/** The [chart], then every day with something done, newest first; what was done can be corrected. */
@Composable
fun PracticeDayList(
    days: List<PracticeDay>,
    changeOf: ChangeOfDay,
    chart: @Composable () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { chart() }
        items(days, key = { it.date.toString() }) { day ->
            DayCard(day) { changeOf(day.date, it) }
        }
    }
}

/** One day with all that was done on it. */
@Composable
fun DayCard(day: PracticeDay, changeOf: (PracticeOfDay) -> (() -> Unit)?) {
    StatisticsCard(rememberDateNames("yMMMMEEEEd")(day.date)) {
        day.practices.forEach { practice ->
            PracticeLine(
                practice,
                trailing = {
                    changeOf(practice)?.let { change ->
                        IconButton(onClick = change) {
                            Icon(
                                TawaIcons.Pencil,
                                contentDescription = stringResource(changeLabelOf(practice.type)),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            ) { DoneText(practice) }
        }
    }
}

/** A card of the Statistics screen, for the days that [title] names. */
@Composable
fun StatisticsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** One practice on a [StatisticsCard]: its colour, its [texts], and what is at the end of the line. */
@Composable
fun PracticeLine(
    practice: PracticeOfDay,
    trailing: @Composable () -> Unit = {},
    texts: @Composable ColumnScope.() -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PracticeDot(practice.colorArgb, Modifier.padding(top = Spacing.sm))
        Column(Modifier.weight(1f), content = texts)
        trailing()
    }
}

@Composable
private fun DoneText(practice: PracticeOfDay) {
    Text(practice.name, style = MaterialTheme.typography.bodyLarge)
    amountText(practice)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    sittingsText(practice, rememberTimeOfDayFormat())?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    practice.sittings.mapNotNull { it.note }.forEach { note ->
        Text(note, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
    }
}

private fun changeLabelOf(type: PracticeType): Str = when (type) {
    PracticeType.TIMED -> Str.stats_change_minutes
    PracticeType.COUNT -> Str.mantras_change
    PracticeType.UNTIMED -> Str.stats_change_times
}

/** Asks for the minutes and the [notes] of the sittings of one day. */
@Composable
fun DayMinutesDialog(
    practice: PracticeOfDay,
    notes: DayNotes,
    onDismiss: () -> Unit,
    onSave: (Map<Long, Int>) -> Unit,
) {
    val times = rememberTimeOfDayFormat()
    SittingMinutesDialog(
        practiceName = practice.name,
        sittings = practice.sittings.map { SittingLength(it.slotId, sittingName(it, times), it.minutes) },
        onSave = onSave,
        onDismiss = onDismiss,
        removed = notes.removed,
        extra = { DayNoteFields(notes) },
    )
}

/** "3 sittings · 25 min", with the minutes that are known, "5 malas", or "2 times"; `null` for what was done once. */
@Composable
fun amountText(practice: PracticeOfDay): String? = when {
    practice.type == PracticeType.TIMED -> listOfNotNull(
        practice.completed.takeIf { it > 0 }?.let { pluralStringResource(Plural.markdown_sittings, it, it) },
        practice.minutes?.let { stringResource(Str.minutes_value, it) },
    ).joinToString(SEPARATOR)
    practice.type == PracticeType.UNTIMED -> when (practice.completed) {
        0 -> stringResource(Str.stats_interrupted)
        // It is listed because it was done.
        1 -> null
        else -> pluralStringResource(Plural.markdown_times, practice.completed, practice.completed)
    }
    practice.malas > 0 -> pluralStringResource(Plural.markdown_malas, practice.malas, practice.malas)
    else -> stringResource(Str.stats_done)
}

/**
 * "7:00 (10 min) · 12:00 · extra (15 min)", without the lengths if the practice is not timed; `null` when there is
 * nothing to say of any sitting.
 */
@Composable
private fun sittingsText(practice: PracticeOfDay, times: TimeOfDayFormat): String? {
    if (practice.type == PracticeType.COUNT) return null
    val timed = practice.type == PracticeType.TIMED
    val texts = practice.sittings.filter { timed || !it.interrupted }.mapNotNull { sitting ->
        val which = sittingName(sitting, times)
        val length = sitting.minutes?.takeIf { timed }?.let { stringResource(Str.minutes_value, it) }
        if (which != null && length != null) "$which ($length)" else which ?: length
    }
    return texts.joinToString(SEPARATOR).ifEmpty { null }
}

/** What tells a sitting from the others of its day; `null` for one without a reminder time. */
@Composable
internal fun sittingName(sitting: DoneSitting, times: TimeOfDayFormat): String? {
    val minuteOfDay = sitting.minuteOfDay
    return when {
        sitting.interrupted -> stringResource(Str.stats_interrupted)
        minuteOfDay != null -> times.format(minuteOfDay)
        sitting.extra -> stringResource(Str.stats_extra)
        else -> null
    }
}
