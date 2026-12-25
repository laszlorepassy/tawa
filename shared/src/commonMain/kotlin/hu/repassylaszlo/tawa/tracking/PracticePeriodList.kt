package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType

/** The [chart], then what was done in each week or month, in the order of [periods]. */
@Composable
fun PracticePeriodList(
    periods: List<PracticePeriod>,
    chart: @Composable () -> Unit = {},
    nameOf: (PracticePeriod) -> String,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item { chart() }
        items(periods, key = { it.first.toString() }) { period ->
            StatisticsCard(nameOf(period)) {
                period.practices.forEach { practice ->
                    PracticeLine(practice) {
                        Text(practice.name, style = MaterialTheme.typography.bodyLarge)
                        Text(totalText(practice), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** As [amountText], but what is only done or not has its times said even if there was one. */
@Composable
private fun totalText(practice: PracticeOfDay): String =
    if (practice.type == PracticeType.UNTIMED && practice.completed > 0) {
        pluralStringResource(Plural.markdown_times, practice.completed, practice.completed)
    } else {
        amountText(practice).orEmpty()
    }
