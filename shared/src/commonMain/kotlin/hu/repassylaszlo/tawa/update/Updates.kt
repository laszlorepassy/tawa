package hu.repassylaszlo.tawa.update

import kotlin.concurrent.Volatile
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.UpdateCheck
import hu.repassylaszlo.tawa.domain.buildOf
import hu.repassylaszlo.tawa.domain.releasedBuild
import kotlin.random.Random
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Tells the runs of the app apart: the one of this start of the app. */
private val THIS_RUN: String = Random.nextLong().toString()

/**
 * Looks for newer versions of the app, and keeps what it found in the app's shared store. [SelfUpdate] installs
 * them. [run] tells this start of the app from the earlier ones, see [UpdateCheck.isOfferedBefore].
 */
class Updates(
    private val dataStore: DataStore<Preferences>,
    private val release: LatestRelease,
    private val timeProvider: TimeProvider,
    private val run: String = THIS_RUN,
) {
    val check: Flow<UpdateCheck> = dataStore.data.map(this::checkIn)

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

    /** An automatic installation begins now; see [UpdateCheck.lastTry]. */
    suspend fun noteTry() {
        val now = timeProvider.now().toEpochMilliseconds()
        dataStore.edit { it[LAST_TRY_KEY] = now }
    }

    /** Closes the notice about [build]. */
    suspend fun dismiss(build: AppBuild) {
        dataStore.edit { it[DISMISSED_KEY] = build.toString() }
    }

    /**
     * The notice of [build] is on the screen, in this run of the app. If the owner does not press its button, the next
     * start of the app installs it at once, see [UpdateCheck.isOfferedBefore].
     */
    suspend fun noteOffered(build: AppBuild) {
        dataStore.edit {
            if (it[OFFERED_KEY] != build.toString()) {
                it[OFFERED_KEY] = build.toString()
                it[OFFERED_RUN_KEY] = run
            }
        }
    }

    private fun checkIn(stored: Preferences): UpdateCheck = UpdateCheck(
        lastLook = stored[LAST_LOOK_KEY]?.let(Instant::fromEpochMilliseconds),
        latest = stored[LATEST_KEY]?.let(::buildOf),
        dismissed = stored[DISMISSED_KEY]?.let(::buildOf),
        waitingSince = stored[WAITING_SINCE_KEY]?.let(Instant::fromEpochMilliseconds),
        lastTry = stored[LAST_TRY_KEY]?.let(Instant::fromEpochMilliseconds),
        isOfferedBefore = stored[OFFERED_KEY] != null && stored[OFFERED_KEY] == stored[LATEST_KEY] &&
            stored[OFFERED_RUN_KEY] != run,
    )

    companion object {
        private val LAST_LOOK_KEY = longPreferencesKey("update_last_look")
        private val LATEST_KEY = stringPreferencesKey("update_latest")
        private val DISMISSED_KEY = stringPreferencesKey("update_dismissed")
        private val FILES_KEY = stringPreferencesKey("update_files")
        private val WAITING_SINCE_KEY = longPreferencesKey("update_waiting_since")
        private val LAST_TRY_KEY = longPreferencesKey("update_last_try")
        private val OFFERED_KEY = stringPreferencesKey("update_offered")
        private val OFFERED_RUN_KEY = stringPreferencesKey("update_offered_run")
        private val FILES = ListSerializer(ReleaseFile.serializer())

        private fun filesIn(stored: Preferences): List<ReleaseFile> = try {
            stored[FILES_KEY]?.let { Json.decodeFromString(FILES, it) }.orEmpty()
        } catch (_: SerializationException) {
            // Of a version that kept them otherwise; the next look writes them again.
            emptyList()
        }
    }
}
