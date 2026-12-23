package hu.repassylaszlo.tawa.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.UpdateCheck
import hu.repassylaszlo.tawa.domain.releasedVersion
import hu.repassylaszlo.tawa.domain.versionOf
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Looks for newer versions of the app, and keeps what it found in the app's shared store. It downloads nothing. */
class Updates @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val release: LatestRelease,
    private val timeProvider: TimeProvider,
) {
    val check: Flow<UpdateCheck> = dataStore.data.map(::checkIn)

    /** Asks for the latest release, if it has not done so today. A failure changes nothing: it tries again tomorrow. */
    suspend fun look(installed: LocalDate?) {
        val today = timeProvider.today()
        var isDue = false
        // Written before asking, so that two calls cannot both ask.
        dataStore.edit {
            isDue = checkIn(it).isDue(installed, today)
            if (isDue) it[LAST_DAY_KEY] = today.toString()
        }
        if (!isDue) return
        val latest = release.title()?.let(::releasedVersion) ?: return
        dataStore.edit { it[LATEST_KEY] = latest.toString() }
    }

    suspend fun setOn(isOn: Boolean) {
        dataStore.edit { it[ON_KEY] = isOn }
    }

    /** Closes the notice about [version]. */
    suspend fun dismiss(version: LocalDate) {
        dataStore.edit { it[DISMISSED_KEY] = version.toString() }
    }

    private companion object {
        val ON_KEY = booleanPreferencesKey("update_check")
        val LAST_DAY_KEY = stringPreferencesKey("update_last_day")
        val LATEST_KEY = stringPreferencesKey("update_latest")
        val DISMISSED_KEY = stringPreferencesKey("update_dismissed")

        fun checkIn(stored: Preferences) = UpdateCheck(
            isOn = stored[ON_KEY] ?: true,
            lastDay = stored[LAST_DAY_KEY]?.let(::versionOf),
            latest = stored[LATEST_KEY]?.let(::versionOf),
            dismissed = stored[DISMISSED_KEY]?.let(::versionOf),
        )
    }
}
