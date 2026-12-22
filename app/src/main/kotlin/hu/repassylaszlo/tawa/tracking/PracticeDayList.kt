package hu.repassylaszlo.tawa.tracking

import android.text.format.DateFormat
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.TimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType
import java.time.format.DateTimeFormatter

private const val SEPARATOR = " · "

/** The Statistics tab's first part: every day with something done, newest first. */
@Composable
internal fun PracticeDayList(days: List<PracticeDay>) {
    if (days.isEmpty()) {
        StatisticsEmptyText(stringResource(R.string.stats_empty))
        return
    }
    val locale = appLocale()
    val dates = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd"), locale)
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
                    }
                }
            }
        }
    }
}

/** "3 sittings · 25 min", with the minutes that are known, or "5 malas". */
@Composable
private fun amountText(practice: PracticeOfDay): String = when {
    practice.type == PracticeType.TIMED -> listOfNotNull(
        practice.completed.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.markdown_sittings, it, it) },
        practice.minutes?.let { stringResource(R.string.minutes_value, it) },
    ).joinToString(SEPARATOR)
    practice.malas > 0 -> pluralStringResource(R.plurals.markdown_malas, practice.malas, practice.malas)
    else -> stringResource(R.string.stats_done)
}

/** "7:00 (10 min) · 12:00 · extra (15 min)"; `null` when there is nothing to say of any sitting. */
@Composable
private fun sittingsText(practice: PracticeOfDay, times: TimeOfDayFormat): String? {
    if (practice.type != PracticeType.TIMED) return null
    val texts = practice.sittings.mapNotNull { sitting ->
        val which = when {
            sitting.interrupted -> stringResource(R.string.stats_interrupted)
            sitting.minuteOfDay != null -> times.format(sitting.minuteOfDay)
            sitting.extra -> stringResource(R.string.stats_extra)
            else -> null
        }
        val length = sitting.minutes?.let { stringResource(R.string.minutes_value, it) }
        if (which != null && length != null) "$which ($length)" else which ?: length
    }
    return texts.joinToString(SEPARATOR).ifEmpty { null }
}
