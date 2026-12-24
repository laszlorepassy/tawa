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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.platform.localizedDateFormat
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType

private const val SEPARATOR = " · "

/** Every day with something done, newest first. */
@Composable
fun PracticeDayList(days: List<PracticeDay>) {
    if (days.isEmpty()) {
        StatisticsEmptyText(stringResource(Str.stats_empty))
        return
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
            DayCard(dates.format(day.date).replaceFirstChar { it.titlecase(locale) }, day.practices)
        }
    }
}

@Composable
private fun DayCard(date: String, practices: List<PracticeOfDay>) {
    val times = rememberTimeOfDayFormat()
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
                    Column {
                        Text(practice.name, style = MaterialTheme.typography.bodyLarge)
                        Text(amountText(practice), style = MaterialTheme.typography.bodyMedium)
                        sittingsText(practice, times)?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        practice.sittings.mapNotNull { it.note }.forEach { note ->
                            Text(note, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                }
            }
        }
    }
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
        val minuteOfDay = sitting.minuteOfDay
        val which = when {
            sitting.interrupted -> stringResource(Str.stats_interrupted)
            minuteOfDay != null -> times.format(minuteOfDay)
            sitting.extra -> stringResource(Str.stats_extra)
            else -> null
        }
        val length = sitting.minutes?.takeIf { timed }?.let { stringResource(Str.minutes_value, it) }
        if (which != null && length != null) "$which ($length)" else which ?: length
    }
    return texts.joinToString(SEPARATOR).ifEmpty { null }
}
