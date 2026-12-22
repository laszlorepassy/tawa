package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Off until asked for: it needs a system permission the app otherwise never mentions. */
const val DEFAULT_DO_NOT_DISTURB_ENABLED = false

/** Whether a sitting turns Do Not Disturb on ([SittingDnd]). One key in the app's shared Preferences store. */
class SittingSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val doNotDisturb: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[DO_NOT_DISTURB_KEY] ?: DEFAULT_DO_NOT_DISTURB_ENABLED }

    suspend fun currentDoNotDisturb(): Boolean = doNotDisturb.first()

    suspend fun setDoNotDisturb(enabled: Boolean) {
        dataStore.edit { it[DO_NOT_DISTURB_KEY] = enabled }
    }

    private companion object {
        val DO_NOT_DISTURB_KEY = booleanPreferencesKey("sitting_do_not_disturb")
    }
}
