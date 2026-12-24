package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.LocalDate

private const val SEPARATOR = " · "

/** Every day with something done, newest first; the minutes of the sittings can be entered or corrected. */
@Composable
fun PracticeDayList(days: List<PracticeDay>, onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit) {
    if (days.isEmpty()) {
        StatisticsEmptyText(stringResource(Str.stats_empty))
        return
    }
    var changing by remember { mutableStateOf<Pair<LocalDate, PracticeOfDay>?>(null) }
    changing?.let { (date, practice) ->
        DayMinutesDialog(practice, onDismiss = { changing = null }) { minutes ->
            onChangeMinutes(practice.practiceId, date, minutes)
            changing = null
        }
    }
    val locale = appLocale()
    val dates = remember(locale) {
        localizedDateFormat("yMMMMEEEEd", locale)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(days, key = { it.date.toString() }) { day ->
            DayCard(dates.format(day.date).replaceFirstChar { it.titlecase(locale) }, day.practices) {
                changing = day.date to it
            }
        }
    }
}

@Composable
private fun DayCard(date: String, practices: List<PracticeOfDay>, onChange: (PracticeOfDay) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(date, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            practices.forEach { practice ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PracticeDot(practice.colorArgb, Modifier.padding(top = Spacing.sm))
                    DoneText(practice, Modifier.weight(1f))
                    if (practice.type == PracticeType.TIMED) {
                        IconButton(onClick = { onChange(practice) }) {
                            Icon(
                                TawaIcons.Pencil,
                                contentDescription = stringResource(Str.stats_change_minutes),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoneText(practice: PracticeOfDay, modifier: Modifier) {
    Column(modifier) {
        Text(practice.name, style = MaterialTheme.typography.bodyLarge)
        Text(amountText(practice), style = MaterialTheme.typography.bodyMedium)
        sittingsText(practice, rememberTimeOfDayFormat())?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        practice.sittings.mapNotNull { it.note }.forEach { note ->
            Text(note, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        }
    }
}

@Composable
private fun DayMinutesDialog(practice: PracticeOfDay, onDismiss: () -> Unit, onSave: (Map<Long, Int>) -> Unit) {
    val times = rememberTimeOfDayFormat()
    SittingMinutesDialog(
        practiceName = practice.name,
        sittings = practice.sittings.map { SittingLength(it.slotId, sittingName(it, times), it.minutes) },
        onSave = onSave,
        onDismiss = onDismiss,
    )
}

/** "3 sittings · 25 min", with the minutes that are known, "5 malas", or "2 times" of what is only done or not. */
@Composable
private fun amountText(practice: PracticeOfDay): String = when {
    practice.type == PracticeType.TIMED -> listOfNotNull(
        practice.completed.takeIf { it > 0 }?.let { pluralStringResource(Plural.markdown_sittings, it, it) },
        practice.minutes?.let { stringResource(Str.minutes_value, it) },
    ).joinToString(SEPARATOR)
    practice.type == PracticeType.UNTIMED -> when (practice.completed) {
        0 -> stringResource(Str.stats_interrupted)
        1 -> stringResource(Str.stats_done)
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
private fun sittingName(sitting: DoneSitting, times: TimeOfDayFormat): String? {
    val minuteOfDay = sitting.minuteOfDay
    return when {
        sitting.interrupted -> stringResource(Str.stats_interrupted)
        minuteOfDay != null -> times.format(minuteOfDay)
        sitting.extra -> stringResource(Str.stats_extra)
        else -> null
    }
}
