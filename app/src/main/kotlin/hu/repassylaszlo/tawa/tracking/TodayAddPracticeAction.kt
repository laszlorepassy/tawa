package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetForm

/** Test tag of the add button. */
const val TODAY_ADD_PRACTICE_FAB_TEST_TAG = "today_add_practice_fab"

@Composable
internal fun TodayEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.today_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Today while there is no practice: the presets, with room for the add button below them. */
@Composable
internal fun TodayPresetOffer(onAddPresets: (Set<PracticePreset>) -> Unit, modifier: Modifier = Modifier) {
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

/** The add button, the same as in [hu.repassylaszlo.tawa.practice.PracticeListScreen]. */
@Composable
internal fun TodayAddPracticeFab(onAddPractice: () -> Unit) {
    FloatingActionButton(
        onClick = onAddPractice,
        modifier = Modifier.testTag(TODAY_ADD_PRACTICE_FAB_TEST_TAG),
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.today_add_practice))
    }
}
