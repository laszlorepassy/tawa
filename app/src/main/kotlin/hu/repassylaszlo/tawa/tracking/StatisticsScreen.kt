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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The Statistics screen: what was done on each day. */
@Composable
fun StatisticsRoute(viewModel: StatisticsViewModel = hiltViewModel()) {
    val days by viewModel.days.collectAsState()
    StatisticsScreen(days ?: return)
}

@Composable
fun StatisticsScreen(days: List<PracticeDay>) {
    Scaffold(topBar = { MenuTopBar(stringResource(R.string.menu_statistics)) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) { PracticeDayList(days) }
    }
}

/** What the Statistics or the Mantras screen says while it has nothing to list. */
@Composable
internal fun StatisticsEmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
