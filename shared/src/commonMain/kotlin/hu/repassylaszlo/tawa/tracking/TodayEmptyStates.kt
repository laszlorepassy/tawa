package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticeListViewModel

/** The Reminders screen on a day without any: [text] says so, and [onAddReminder], where there is one, adds one. */
@Composable
fun TodayEmptyState(text: String, modifier: Modifier = Modifier, onAddReminder: (() -> Unit)? = null) {
    Box(modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            onAddReminder?.let { Button(onClick = it) { Text(stringResource(Str.today_add_reminder)) } }
        }
    }
}

/** Asks which practice gets a reminder; without any practice it goes on to a new one, with `null`. */
@Composable
fun ReminderPracticeDialog(
    onChoose: (Long?) -> Unit,
    onDismiss: () -> Unit,
    viewModel: PracticeListViewModel = tawaViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    if (!state.isLoaded) return
    val practices = state.items.map { it.practice }.filterNot { it.archived }
    if (practices.isEmpty()) {
        LaunchedEffect(Unit) { onChoose(null) }
        return
    }
    PracticeChoiceDialog(stringResource(Str.today_choose_practice), practices, onDismiss) { onChoose(it.id) }
}

@Composable
internal fun PracticeChoiceDialog(
    title: String,
    practices: List<Practice>,
    onDismiss: () -> Unit,
    onChoose: (Practice) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                practices.forEach { practice ->
                    TextButton(onClick = { onChoose(practice) }) { Text(practice.name) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
