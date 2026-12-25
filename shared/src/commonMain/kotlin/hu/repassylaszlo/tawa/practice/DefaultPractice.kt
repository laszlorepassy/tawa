package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Gives [PracticePreset.DEFAULT] once to whoever had the app before there was one. A new user starts with an empty
 * list, and finds it among the templates. Once added it is the user's own: when deleted it does not come back.
 */
class DefaultPractice @Inject constructor(
    private val settingsStore: ReminderSettingsStore,
    private val presetCreator: PresetCreator,
) {
    suspend fun addOnce() {
        if (!settingsStore.onboardingDone.first() || settingsStore.defaultPracticeOffered.first()) return
        presetCreator.createDefault()
        settingsStore.setDefaultPracticeOffered()
    }
}
