package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.time.elapsedMillis
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val KEY_RUNNING = "running"
private const val KEY_UNASSIGNED = "unassigned"
private const val KEY_INTERRUPTED = "interrupted"
private const val KEY_LAST_MINUTES = "lastMinutes"
private const val MILLIS_PER_MINUTE = 60_000L
private val ONE = Sitting.serializer()
private val WAITING = ListSerializer(Sitting.serializer())

/** The reminder time a sitting was started from; [slotId] is `null` for a practice without one. */
@Serializable
data class SittingSlot(val practiceId: Long, val slotId: Long?)

/** One countdown. [date] is the day it is recorded on, [startMinute] when it began. */
@Serializable
data class Sitting(
    /** On the [elapsedMillis] clock, which restarts with a phone; hence [boot]. */
    val endAt: Long,
    val boot: Int,
    val minutes: Int,
    val date: String,
    val startMinute: Int,
    /** Shown above the countdown; `null` for a freely started one. */
    val name: String? = null,
    val slot: SittingSlot? = null,
    /** A reminder's "Yes" is recorded when it is given, so its countdown only adds its length to it. */
    val recorded: Boolean = false,
    /** Stopped before its end; [minutes] is then what was sat. */
    val interrupted: Boolean = false,
) {
    val isOver: Boolean get() = endAt <= elapsedMillis()

    /** This sitting as stopped now, with its whole minutes so far; `null` under one minute. */
    fun interruptedNow(): Sitting? {
        val left = endAt - elapsedMillis()
        val sat = ((minutes * MILLIS_PER_MINUTE - left) / MILLIS_PER_MINUTE).toInt()
        return if (sat < 1) null else copy(minutes = sat, interrupted = true)
    }
}

/** Where [SittingStore] keeps its texts. */
interface SittingDisk {
    /** A number that changes when the [elapsedMillis] clock restarts. */
    val boot: Int

    fun read(key: String): String?

    /** `null` removes it. Returns once it is on the disk. */
    fun write(key: String, value: String?)
}

/**
 * The running sitting, the ended ones whose practice still has to be asked for, and a stopped one until its
 * minutes are recorded. All are on disk, so a sitting outlives the screen and the process, and is recorded
 * by whoever sees its end first.
 */
@Singleton
class SittingStore @Inject constructor(private val disk: SittingDisk) {
    val boot: Int = disk.boot

    private val mutableRunning = MutableStateFlow(read(KEY_RUNNING, ONE)?.takeIf { it.boot == boot })
    private val mutableUnassigned = MutableStateFlow(read(KEY_UNASSIGNED, WAITING).orEmpty())
    private val mutableInterrupted = MutableStateFlow(read(KEY_INTERRUPTED, ONE))

    val running: StateFlow<Sitting?> = mutableRunning.asStateFlow()

    /** Oldest first. */
    val unassigned: StateFlow<List<Sitting>> = mutableUnassigned.asStateFlow()

    val interrupted: StateFlow<Sitting?> = mutableInterrupted.asStateFlow()

    /** The length of the sitting that was started last; `null` before the first one. */
    var lastMinutes: Int? = disk.read(KEY_LAST_MINUTES)?.toIntOrNull()
        private set

    fun setRunning(sitting: Sitting?) {
        if (sitting != null) {
            disk.write(KEY_LAST_MINUTES, sitting.minutes.toString())
            lastMinutes = sitting.minutes
        }
        write(KEY_RUNNING, ONE, sitting)
        mutableRunning.value = sitting
    }

    fun setUnassigned(sittings: List<Sitting>) {
        write(KEY_UNASSIGNED, WAITING, sittings.ifEmpty { null })
        mutableUnassigned.value = sittings
    }

    fun setInterrupted(sitting: Sitting?) {
        write(KEY_INTERRUPTED, ONE, sitting)
        mutableInterrupted.value = sitting
    }

    private fun <T> read(key: String, format: KSerializer<T>): T? = disk.read(key)?.let { json ->
        try {
            Json.decodeFromString(format, json)
        } catch (_: SerializationException) {
            null
        }
    }

    private fun <T> write(key: String, format: KSerializer<T>, value: T?) =
        disk.write(key, value?.let { Json.encodeToString(format, it) })
}
