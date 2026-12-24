package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.ui.MainScreen
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Whether notifications were ever asked for (see [NotificationPermission]), whether onboarding is finished and the
 * presets were skipped there, whether the default practice was offered, and the main screen the app was left on.
 */
class ReminderSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val onboardingDone: Flow<Boolean> = dataStore.data.map { it[ONBOARDING_DONE_KEY] ?: false }

    /** Skipped on the first page, so Today does not offer them again. */
    val presetsSkipped: Flow<Boolean> = dataStore.data.map { it[PRESETS_SKIPPED_KEY] ?: false }

    /** On the first page, or by adding it, see `DefaultPractice`. */
    val defaultPracticeOffered: Flow<Boolean> = dataStore.data.map { it[DEFAULT_PRACTICE_OFFERED_KEY] ?: false }

    val lastScreen: Flow<MainScreen> = dataStore.data.map { settings ->
        MainScreen.entries.firstOrNull { it.name == settings[LAST_SCREEN_KEY] } ?: MainScreen.REMINDERS
    }

    // Suppressed because `detektMain` cannot see that `DataStore<Preferences>.edit` suspends.
    @Suppress("RedundantSuspendModifier")
    suspend fun hasRequestedNotificationPermission(): Boolean =
        dataStore.data.map { it[REQUESTED_NOTIFICATION_PERMISSION_KEY] ?: false }.first()

    @Suppress("RedundantSuspendModifier")
    suspend fun recordRequestedNotificationPermission() {
        dataStore.edit { it[REQUESTED_NOTIFICATION_PERMISSION_KEY] = true }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setOnboardingDone(presetsSkipped: Boolean) {
        dataStore.edit {
            it[ONBOARDING_DONE_KEY] = true
            it[PRESETS_SKIPPED_KEY] = presetsSkipped
            it[DEFAULT_PRACTICE_OFFERED_KEY] = true
        }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setDefaultPracticeOffered() {
        dataStore.edit { it[DEFAULT_PRACTICE_OFFERED_KEY] = true }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setLastScreen(screen: MainScreen) {
        dataStore.edit { it[LAST_SCREEN_KEY] = screen.name }
    }

    companion object {
        val REQUESTED_NOTIFICATION_PERMISSION_KEY = booleanPreferencesKey("requested_notification_permission")
        val ONBOARDING_DONE_KEY = booleanPreferencesKey("onboarding_done")
        val PRESETS_SKIPPED_KEY = booleanPreferencesKey("presets_skipped")
        val DEFAULT_PRACTICE_OFFERED_KEY = booleanPreferencesKey("default_practice_offered")
        val LAST_SCREEN_KEY = stringPreferencesKey("last_screen")
    }
}
