package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetForm

@Composable
fun TodayEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically),
    ) {
        Text(stringResource(Str.today_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        AddPracticeHint()
    }
}

/** Today while there is no practice: the presets, and where to add one that is not among them. */
@Composable
fun TodayPresetOffer(onAddPresets: (Set<PracticePreset>) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
    ) {
        PresetForm(present = emptySet(), onAdd = onAddPresets)
        AddPracticeHint(Modifier.fillMaxWidth())
    }
}

/** Points to the three dots of [TodayHeader]: nothing else on an empty Today shows the way to a new practice. */
@Composable
private fun AddPracticeHint(modifier: Modifier = Modifier) = Text(
    stringResource(Str.today_add_hint),
    modifier = modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)
