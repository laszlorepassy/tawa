package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Whether notifications were ever asked for (see [NotificationPermission]), and whether onboarding is finished. */
class ReminderSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val onboardingDone: Flow<Boolean> = dataStore.data.map { it[ONBOARDING_DONE_KEY] ?: false }

    /** Whether the line about the volume buttons was put away on the mantra counter. */
    val counterHintSeen: Flow<Boolean> = dataStore.data.map { it[COUNTER_HINT_SEEN_KEY] ?: false }

    /** Whether the page the app begins with while empty was answered with "Later". */
    val startPutOff: Flow<Boolean> = dataStore.data.map { it[START_PUT_OFF_KEY] ?: false }

    // Suppressed because `detektMain` cannot see that `DataStore<Preferences>.edit` suspends.
    @Suppress("RedundantSuspendModifier")
    suspend fun hasRequestedNotificationPermission(): Boolean =
        dataStore.data.map { it[REQUESTED_NOTIFICATION_PERMISSION_KEY] ?: false }.first()

    @Suppress("RedundantSuspendModifier")
    suspend fun recordRequestedNotificationPermission() {
        dataStore.edit { it[REQUESTED_NOTIFICATION_PERMISSION_KEY] = true }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setOnboardingDone() {
        dataStore.edit { it[ONBOARDING_DONE_KEY] = true }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setCounterHintSeen() {
        dataStore.edit { it[COUNTER_HINT_SEEN_KEY] = true }
    }

    @Suppress("RedundantSuspendModifier")
    suspend fun setStartPutOff() {
        dataStore.edit { it[START_PUT_OFF_KEY] = true }
    }

    companion object {
        val REQUESTED_NOTIFICATION_PERMISSION_KEY = booleanPreferencesKey("requested_notification_permission")
        val ONBOARDING_DONE_KEY = booleanPreferencesKey("onboarding_done")
        val COUNTER_HINT_SEEN_KEY = booleanPreferencesKey("counter_hint_seen")
        val START_PUT_OFF_KEY = booleanPreferencesKey("start_put_off")
    }
}
