package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel

/** The [setup] of a practice that rows of settings show, and how they [change] it. */
class SetupEditor(val setup: SittingSetup, val change: (SetupChoices) -> Unit)

/** [key]: the [setupKey] of the practice. */
@Composable
internal fun setupEditor(key: String, viewModel: SittingSettingsViewModel = tawaViewModel()): SetupEditor {
    val setups by viewModel.setups.collectAsState()
    return SetupEditor(setups.of(key)) { viewModel.change(key, it) }
}
