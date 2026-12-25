package hu.repassylaszlo.tawa.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.UpdateCheck
import hu.repassylaszlo.tawa.domain.buildOf
import hu.repassylaszlo.tawa.domain.releasedBuild
import hu.repassylaszlo.tawa.portability.SettingKeys
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Looks for newer versions of the app, and keeps what it found in the app's shared store. It downloads nothing. */
class Updates @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val release: LatestRelease,
    private val timeProvider: TimeProvider,
) {
    val check: Flow<UpdateCheck> = dataStore.data.map(::checkIn)

    /** Until it first asks: an app that has just been started has its own [Updates]. */
    @Volatile
    private var isStarting = true

    /**
     * Asks for the latest release if it is time to, so it may be called at any time. A failure changes nothing: it
     * tries again when it is next due.
     */
    suspend fun look(installed: AppBuild?) {
        if (!isDueNow(installed)) return
        val latest = release.read()?.let { releasedBuild(it.title, it.notes) } ?: return
        dataStore.edit { it[LATEST_KEY] = latest.toString() }
    }

    /** Of the calls at the same time, only one gets `true`, and this counts as a look. */
    private suspend fun isDueNow(installed: AppBuild?): Boolean {
        val now = timeProvider.now()
        var isDue = check.first().isDue(installed, now, isStarting)
        // Looked at again where it is written, but not written when there is nothing to do.
        if (isDue) dataStore.edit {
            isDue = checkIn(it).isDue(installed, now, isStarting)
            if (isDue) {
                it[LAST_LOOK_KEY] = now.toEpochMilli()
                isStarting = false
            }
        }
        return isDue
    }

    suspend fun setOn(isOn: Boolean) {
        dataStore.edit { it[ON_KEY] = isOn }
    }

    /** Closes the notice about [build]. */
    suspend fun dismiss(build: AppBuild) {
        dataStore.edit { it[DISMISSED_KEY] = build.toString() }
    }

    companion object {
        private val ON_KEY = booleanPreferencesKey("update_check")
        private val LAST_LOOK_KEY = longPreferencesKey("update_last_look")
        private val LATEST_KEY = stringPreferencesKey("update_latest")
        private val DISMISSED_KEY = stringPreferencesKey("update_dismissed")

        /** For the backups. */
        val KEYS = SettingKeys(switches = listOf(ON_KEY))

        private fun checkIn(stored: Preferences) = UpdateCheck(
            isOn = stored[ON_KEY] ?: true,
            lastLook = stored[LAST_LOOK_KEY]?.let(Instant::ofEpochMilli),
            latest = stored[LATEST_KEY]?.let(::buildOf),
            dismissed = stored[DISMISSED_KEY]?.let(::buildOf),
        )
    }
}
