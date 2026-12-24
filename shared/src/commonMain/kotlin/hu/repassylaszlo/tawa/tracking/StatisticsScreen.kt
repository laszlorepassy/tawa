package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import java.time.LocalDate

/** The Statistics screen: what was done on each day. */
@Composable
fun StatisticsRoute(viewModel: StatisticsViewModel = tawaViewModel()) {
    val days by viewModel.days.collectAsState()
    StatisticsScreen(days ?: return, viewModel::setMinutes)
}

@Composable
fun StatisticsScreen(
    days: List<PracticeDay>,
    onChangeMinutes: (Long, LocalDate, Map<Long, Int>) -> Unit = { _, _, _ -> },
) {
    Scaffold(topBar = { MenuTopBar(stringResource(Str.menu_statistics)) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) { PracticeDayList(days, onChangeMinutes) }
    }
}

/** What the Statistics or the Mantras screen says while it has nothing to list. */
@Composable
fun StatisticsEmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
