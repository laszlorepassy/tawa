package hu.repassylaszlo.tawa.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PresetsViewModel @Inject constructor(private val presetCreator: PresetCreator) : ViewModel() {
    /** `null` until the first read, so a present preset never flashes as one that can be ticked. */
    val present: StateFlow<Set<PracticePreset>?> =
        presetCreator.present.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun add(presets: Set<PracticePreset>) {
        viewModelScope.launch { presetCreator.create(presets) }
    }
}
