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
    private val soundPreview: SoundPreview,
) : ViewModel() {
    val doNotDisturb: StateFlow<Boolean> =
        settingsStore.doNotDisturb.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_DO_NOT_DISTURB_ENABLED)

    val setups: StateFlow<SittingSetups> =
        settingsStore.setups.stateIn(viewModelScope, SharingStarted.Eagerly, SittingSetups())

    val wordings: StateFlow<Map<SittingText, String>> =
        settingsStore.wordings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** [key]: `null` for the general setup. */
    fun change(key: String?, choices: SetupChoices) {
        viewModelScope.launch { settingsStore.change(key, choices) }
    }

    fun setWording(text: SittingText, own: String?) {
        viewModelScope.launch { settingsStore.setWording(text, own) }
    }

    fun preview(sound: GongSound) = soundPreview.play(sound)

    fun stopPreview() = soundPreview.stop()

    fun setDoNotDisturb(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDoNotDisturb(enabled) }
    }
}
