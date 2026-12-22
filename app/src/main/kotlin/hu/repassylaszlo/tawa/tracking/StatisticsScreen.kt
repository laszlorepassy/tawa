package hu.repassylaszlo.tawa.tracking

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The Statistics tab: what was done on each day, and the mantra totals. */
@Composable
fun StatisticsRoute(onBack: () -> Unit, viewModel: StatisticsViewModel = hiltViewModel()) {
    val days by viewModel.days.collectAsState()
    val practices by viewModel.practices.collectAsState()
    val added by viewModel.added.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    BackHandler(onBack = onBack)
    LaunchedEffect(added) {
        val shown = added ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = resources.getQuantityString(R.plurals.mantras_added, shown.malas, shown.malas),
            actionLabel = resources.getString(R.string.mantras_undo),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(shown)
        viewModel.forget(shown)
    }
    val doneDays = days ?: return
    StatisticsScreen(doneDays, practices ?: return, viewModel::add, viewModel::setTotal, snackbar = snackbar)
}

enum class StatisticsPart(@param:StringRes val label: Int) {
    DAYS(R.string.stats_days),
    MANTRAS(R.string.stats_mantras),
}

@Composable
@Suppress("LongParameterList") // State, events and the two things a test or a sample presets.
fun StatisticsScreen(
    days: List<PracticeDay>,
    practices: List<MantraStats>,
    onAdd: (Long, Int) -> Unit,
    onSetTotal: (Long, Int) -> Unit,
    initialPart: StatisticsPart = StatisticsPart.DAYS,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var part by rememberSaveable { mutableStateOf(initialPart) }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md),
            ) {
                StatisticsPart.entries.forEach { choice ->
                    SegmentedButton(
                        selected = choice == part,
                        onClick = { part = choice },
                        shape = SegmentedButtonDefaults.itemShape(choice.ordinal, StatisticsPart.entries.size),
                        icon = {},
                    ) { Text(stringResource(choice.label)) }
                }
            }
            when (part) {
                StatisticsPart.DAYS -> PracticeDayList(days)
                StatisticsPart.MANTRAS -> MantraTotals(practices, onAdd, onSetTotal)
            }
        }
    }
}

@Composable
internal fun StatisticsEmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
