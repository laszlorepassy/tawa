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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.text.NumberFormat

private data class MantraQuestion(val practice: MantraStats, val setsTotal: Boolean)

/** The Statistics tab's second part: how far each mantra practice is, and its last week. */
@Composable
internal fun MantraTotals(practices: List<MantraStats>, onAdd: (Long, Int) -> Unit, onSetTotal: (Long, Int) -> Unit) {
    var question by remember { mutableStateOf<MantraQuestion?>(null) }
    question?.let { asked ->
        val answer: (Int) -> Unit = { malas ->
            question = null
            val practiceId = asked.practice.practiceId
            if (asked.setsTotal) onSetTotal(practiceId, malas) else onAdd(practiceId, malas)
        }
        if (asked.setsTotal) {
            MalaTotalDialog(asked.practice.name, asked.practice.total, answer) { question = null }
        } else {
            MalaCountDialog(asked.practice.name, initial = null, onConfirm = answer, onDismiss = { question = null })
        }
    }
    if (practices.isEmpty()) {
        StatisticsEmptyText(stringResource(R.string.mantras_empty))
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(practices, key = { it.practiceId }) { practice ->
            MantraCard(practice) { setsTotal -> question = MantraQuestion(practice, setsTotal) }
        }
    }
}

@Composable
private fun MantraCard(practice: MantraStats, onAsk: (setsTotal: Boolean) -> Unit) {
    val locale = appLocale()
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PracticeDot(practice.colorArgb)
                Text(practice.name, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = pluralStringResource(R.plurals.mantras_malas, practice.total, numbers.format(practice.total)),
                style = MaterialTheme.typography.headlineMedium,
            )
            Detail(stringResource(R.string.mantras_mantras, numbers.format(practice.mantras)))
            Detail(stringResource(R.string.mantras_today, practice.today))
            MantraWeek(practice.days, practice.colorArgb)
            Detail(stringResource(R.string.mantras_week, practice.week))
            // One below the other: side by side the two labels do not fit a narrow phone.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onAsk(true) }) { Text(stringResource(R.string.mantras_set_total)) }
                TextButton(onClick = { onAsk(false) }) { Text(stringResource(R.string.mantras_add)) }
            }
        }
    }
}

@Composable
private fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
