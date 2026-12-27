package hu.repassylaszlo.tawa.update

import kotlin.concurrent.Volatile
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
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Looks for newer versions of the app, and keeps what it found in the app's shared store. [SelfUpdate] installs
 * them.
 */
class Updates @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val release: LatestRelease,
    private val timeProvider: TimeProvider,
) {
    val check: Flow<UpdateCheck> = dataStore.data.map(::checkIn)

    /** The files of the latest release. */
    val files: Flow<List<ReleaseFile>> = dataStore.data.map(::filesIn)

    /** Until it first asks: an app that has just been started has its own [Updates]. */
    @Volatile
    private var isStarting = true

    /**
     * Asks for the latest release if it is time to, so it may be called at any time. A failure changes nothing: it
     * tries again when it is next due.
     */
    suspend fun look(installed: AppBuild?) {
        if (isDueNow(installed)) refresh(installed)
    }

    /** Asks for the latest release now; `false` if that failed. */
    suspend fun refresh(installed: AppBuild?): Boolean {
        val found = release.read() ?: return false
        val latest = releasedBuild(found.title, found.notes) ?: return false
        val now = timeProvider.now().toEpochMilliseconds()
        dataStore.edit {
            it[LATEST_KEY] = latest.toString()
            it[FILES_KEY] = Json.encodeToString(FILES, found.files)
            if (installed == null || !latest.isNewerThan(installed)) {
                it.remove(WAITING_SINCE_KEY)
            } else if (it[WAITING_SINCE_KEY] == null) {
                it[WAITING_SINCE_KEY] = now
            }
        }
        return true
    }

    /** Of the calls at the same time, only one gets `true`, and this counts as a look. */
    private suspend fun isDueNow(installed: AppBuild?): Boolean {
        val now = timeProvider.now()
        var isDue = check.first().isDue(installed, now, isStarting)
        // Looked at again where it is written, but not written when there is nothing to do.
        if (isDue) dataStore.edit {
            isDue = checkIn(it).isDue(installed, now, isStarting)
            if (isDue) {
                it[LAST_LOOK_KEY] = now.toEpochMilliseconds()
                isStarting = false
            }
        }
        return isDue
    }

    suspend fun setOn(isOn: Boolean) {
        dataStore.edit { it[ON_KEY] = isOn }
    }

    suspend fun setAutomatic(isAutomatic: Boolean) {
        dataStore.edit { it[AUTOMATIC_KEY] = isAutomatic }
    }

    /** An automatic installation begins now; see [UpdateCheck.lastTry]. */
    suspend fun noteTry() {
        val now = timeProvider.now().toEpochMilliseconds()
        dataStore.edit { it[LAST_TRY_KEY] = now }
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
        private val AUTOMATIC_KEY = booleanPreferencesKey("update_automatic")
        private val FILES_KEY = stringPreferencesKey("update_files")
        private val WAITING_SINCE_KEY = longPreferencesKey("update_waiting_since")
        private val LAST_TRY_KEY = longPreferencesKey("update_last_try")
        private val FILES = ListSerializer(ReleaseFile.serializer())

        /** For the backups. */
        val KEYS = SettingKeys(switches = listOf(ON_KEY, AUTOMATIC_KEY))

        private fun checkIn(stored: Preferences) = UpdateCheck(
            isOn = stored[ON_KEY] ?: true,
            lastLook = stored[LAST_LOOK_KEY]?.let(Instant::fromEpochMilliseconds),
            latest = stored[LATEST_KEY]?.let(::buildOf),
            dismissed = stored[DISMISSED_KEY]?.let(::buildOf),
            isAutomatic = stored[AUTOMATIC_KEY] ?: true,
            waitingSince = stored[WAITING_SINCE_KEY]?.let(Instant::fromEpochMilliseconds),
            lastTry = stored[LAST_TRY_KEY]?.let(Instant::fromEpochMilliseconds),
        )

        private fun filesIn(stored: Preferences): List<ReleaseFile> = try {
            stored[FILES_KEY]?.let { Json.decodeFromString(FILES, it) }.orEmpty()
        } catch (_: SerializationException) {
            // Of a version that kept them otherwise; the next look writes them again.
            emptyList()
        }
    }
}
