package hu.repassylaszlo.tawa.reminding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Settings side of [SittingSettingsStore]. */
@HiltViewModel
class SittingSettingsViewModel @Inject constructor(
    private val settingsStore: SittingSettingsStore,
) : ViewModel() {
    val doNotDisturb: StateFlow<Boolean> =
        settingsStore.doNotDisturb.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_DO_NOT_DISTURB_ENABLED)

    val signal: StateFlow<SittingSignal> =
        settingsStore.signal.stateIn(viewModelScope, SharingStarted.Eagerly, SittingSignal.CHIME)

    fun setSignal(signal: SittingSignal) {
        viewModelScope.launch { settingsStore.setSignal(signal) }
    }

    fun setDoNotDisturb(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDoNotDisturb(enabled) }
    }
}
