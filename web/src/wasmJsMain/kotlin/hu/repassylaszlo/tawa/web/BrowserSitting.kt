package hu.repassylaszlo.tawa.web

import hu.repassylaszlo.tawa.reminding.Sitting
import hu.repassylaszlo.tawa.reminding.SittingAfterGap
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.sittingAfterGap
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The prefix of the running sitting's texts in the local storage; each key is one text, as on the desktop. */
private const val SITTING_PREFIX = "tawa.sitting-"

/**
 * Where the running sitting is kept in the browser: one local-storage entry for each text, so that a reload or a
 * restart of the browser goes on with it. The clock is the wall clock, which the browser does not restart.
 */
class LocalStorageSittingDisk : SittingDisk {
    override val boot: Int = 0

    /** What did not fit into the storage; it lasts as long as the page. */
    private val unstored = mutableMapOf<String, String>()

    override fun read(key: String): String? = unstored[key] ?: storedText(SITTING_PREFIX + key)

    override fun write(key: String, value: String?) {
        unstored.remove(key)
        if (value == null) {
            removeText(SITTING_PREFIX + key)
        } else if (!storeMakingRoom(SITTING_PREFIX + key, value)) {
            removeText(SITTING_PREFIX + key)
            unstored[key] = value
        }
        // A sitting that starts is signed at once, and one that ends has no sign left: a sign of an earlier sitting
        // must never be taken for the last sign of this one.
        if (SITTING_PREFIX + key == RUNNING_KEY) {
            if (value == null) removeText(LAST_SIGN_KEY) else storeTextIfRoom(LAST_SIGN_KEY, wallClockMillis().toString())
        }
    }
}

/** A full storage gives up its oldest safety copy for the running sitting. */
private fun storeMakingRoom(key: String, value: String): Boolean {
    if (storeTextIfRoom(key, value)) return true
    val oldest = LocalStorageOwnFolder().names().minOrNull() ?: return false
    removeText(COPY_PREFIX + oldest)
    return storeTextIfRoom(key, value)
}

// The running sitting is on the disk under the keys of SittingStore, with the prefix of this file. The last sign of the
// page is kept beside it, so that a sitting whose tab went away is recorded to its last sign, not to its full length.
private const val RUNNING_KEY = SITTING_PREFIX + "running"
private const val INTERRUPTED_KEY = SITTING_PREFIX + "interrupted"
private const val LAST_SIGN_KEY = SITTING_PREFIX + "last-sign"

private val SITTING_FORMAT = Json { ignoreUnknownKeys = true }

/**
 * Called before the app starts, once the page has the data: a sitting that was running when its page went away is
 * recorded as the desktop records one stopped early, with the minutes sat up to its last sign. A reload or a quick
 * reopen goes on with it (see [sittingAfterGap]). Another tab never gets here while this one has the data.
 */
fun recoverAbandonedSitting(nowMillis: Long) {
    val json = storedText(RUNNING_KEY)?.toString() ?: return
    val running = try {
        SITTING_FORMAT.decodeFromString(Sitting.serializer(), json)
    } catch (_: SerializationException) {
        return
    }
    val lastSign = storedText(LAST_SIGN_KEY)?.toString()?.toLongOrNull() ?: return
    val outcome = sittingAfterGap(running, lastSign, nowMillis)
    if (outcome is SittingAfterGap.EndedAtLastSign) {
        removeText(RUNNING_KEY)
        removeText(LAST_SIGN_KEY)
        outcome.kept?.let { storeText(INTERRUPTED_KEY, SITTING_FORMAT.encodeToString(Sitting.serializer(), it)) }
    }
}

/** Keeps the last sign of the page while a sitting runs; called every few seconds, also when the page is in the background. */
fun signSittingAlive(nowMillis: Long) {
    if (storedText(RUNNING_KEY) != null) storeTextIfRoom(LAST_SIGN_KEY, nowMillis.toString())
}

/** The wall clock now, in epoch milliseconds. */
private fun wallClockMillis(): Long = clockNow().toLong()

private fun clockNow(): Double = js("Date.now()")

/** The last sign when the page is hidden or closed, which may be the last one there is. */
fun signSittingOnHide(): Unit = js(
    """window.addEventListener('pagehide', () => {
        if (localStorage.getItem('tawa.sitting-running') !== null) {
            localStorage.setItem('tawa.sitting-last-sign', String(Date.now()));
        }
    })""",
)
