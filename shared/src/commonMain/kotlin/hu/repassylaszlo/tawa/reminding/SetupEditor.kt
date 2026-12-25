package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel

/** The practice whose setup is changed, by its [setupKey]. */
data class SetupOwner(val key: String, val name: String)

/** The [setup] that rows of settings show, that of one practice or the general one, and how they [change] it. */
class SetupEditor(val setup: SittingSetup, val isGeneral: Boolean, val change: (SetupChoices) -> Unit)

/** [key]: `null` for the general setup. */
@Composable
internal fun setupEditor(key: String?, viewModel: SittingSettingsViewModel = tawaViewModel()): SetupEditor {
    val setups by viewModel.setups.collectAsState()
    return SetupEditor(setups.of(key), isGeneral = key == null) { viewModel.change(key, it) }
}
