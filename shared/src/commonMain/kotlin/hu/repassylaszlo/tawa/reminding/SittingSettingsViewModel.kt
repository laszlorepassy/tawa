package hu.repassylaszlo.tawa.reminding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Settings side of [SittingSettingsStore]. */
class SittingSettingsViewModel @Inject constructor(
    private val settingsStore: SittingSettingsStore,
) : ViewModel() {
    val doNotDisturb: StateFlow<Boolean> =
        settingsStore.doNotDisturb.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_DO_NOT_DISTURB_ENABLED)

    val signal: StateFlow<SittingSignal> =
        settingsStore.signal.stateIn(viewModelScope, SharingStarted.Eagerly, SittingSignal.CHIME)

    val preparationSeconds: StateFlow<Int> =
        settingsStore.preparationSeconds.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val intervalGong: StateFlow<IntervalGong> =
        settingsStore.intervalGong.stateIn(viewModelScope, SharingStarted.Eagerly, IntervalGong.OFF)

    val texts: StateFlow<Map<SittingText, SittingTextChoice>> =
        settingsStore.texts.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setTextShown(text: SittingText, shown: Boolean) {
        viewModelScope.launch { settingsStore.setTextShown(text, shown) }
    }

    fun setOwnText(text: SittingText, own: String?) {
        viewModelScope.launch { settingsStore.setOwnText(text, own) }
    }

    fun setPreparationSeconds(seconds: Int) {
        viewModelScope.launch { settingsStore.setPreparationSeconds(seconds) }
    }

    fun setIntervalGong(interval: IntervalGong) {
        viewModelScope.launch { settingsStore.setIntervalGong(interval) }
    }

    fun setSignal(signal: SittingSignal) {
        viewModelScope.launch { settingsStore.setSignal(signal) }
    }

    fun setDoNotDisturb(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDoNotDisturb(enabled) }
    }
}
