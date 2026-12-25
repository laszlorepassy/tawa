package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetForm

/** Test tag of the add button. */
const val TODAY_ADD_PRACTICE_FAB_TEST_TAG = "today_add_practice_fab"

@Composable
fun TodayEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(Str.today_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Today while there is no practice: the presets, with room for the add button below them. */
@Composable
fun TodayPresetOffer(onAddPresets: (Set<PracticePreset>) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg)
            .padding(bottom = FAB_SCROLL_CLEARANCE),
        verticalArrangement = Arrangement.Center,
    ) {
        PresetForm(present = emptySet(), onAdd = onAddPresets)
    }
}

/** The add button and, beside it, the way to the ready-made practices, unless Today offers those already. */
@Composable
fun TodayAddButtons(onAddPractice: () -> Unit, onOpenPresets: (() -> Unit)?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onOpenPresets != null) {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(Str.presets_title)) },
                // Material keeps the text from the screen reader.
                icon = { Icon(TawaIcons.Layers, contentDescription = stringResource(Str.presets_title)) },
                onClick = onOpenPresets,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }
        TodayAddPracticeFab(onAddPractice)
    }
}

/** The add button, the same as in [hu.repassylaszlo.tawa.practice.PracticeListScreen]. */
@Composable
private fun TodayAddPracticeFab(onAddPractice: () -> Unit) {
    FloatingActionButton(
        onClick = onAddPractice,
        modifier = Modifier.testTag(TODAY_ADD_PRACTICE_FAB_TEST_TAG),
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(Str.today_add_practice))
    }
}
