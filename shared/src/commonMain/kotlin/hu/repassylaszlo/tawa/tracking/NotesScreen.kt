package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** All that was written about the sittings, newest first, with a search in the texts and the practice names. */
@Composable
fun NotesScreen(days: List<PracticeDay>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(days, query) { days.sittingNotes(query) }
    val hasNotes = remember(days) { days.sittingNotes().isNotEmpty() }
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(stringResource(Str.notes_title)) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (!hasNotes) {
                StatisticsEmptyText(stringResource(Str.notes_empty))
                return@Column
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(Str.notes_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
            )
            if (found.isEmpty()) {
                StatisticsEmptyText(stringResource(Str.notes_no_match))
            } else {
                NoteList(found)
            }
        }
    }
}

@Composable
private fun NoteList(notes: List<SittingNote>) {
    val dates = rememberDateNames("yMMMMEEEEd")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(notes, key = { "${it.date} ${it.practice.practiceId} ${it.slotId}" }) { note ->
            StatisticsCard(dates(note.date)) {
                PracticeLine(note.practice) {
                    Text(note.practice.name, style = MaterialTheme.typography.bodyLarge)
                    Text(note.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
