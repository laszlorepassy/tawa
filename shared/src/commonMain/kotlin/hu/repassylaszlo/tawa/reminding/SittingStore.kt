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
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private const val KEY_RUNNING = "running"
private const val KEY_UNASSIGNED = "unassigned"
private const val KEY_INTERRUPTED = "interrupted"
private const val KEY_LAST_MINUTES = "lastMinutes"
private const val KEY_WAITING_REMINDERS = "waitingReminders"
private const val KEY_OPEN_PRACTICE = "openPractice"
private const val KEY_FREE_CHOICE = "freeChoice"
private const val MILLIS_PER_MINUTE = 60_000L

/** What an earlier version kept of a sitting and this one does not know is left out. */
private val FORMAT = Json { ignoreUnknownKeys = true }
private val ONE = Sitting.serializer()
private val WAITING = ListSerializer(Sitting.serializer())
private val OCCURRENCES = ListSerializer(Long.serializer())

/** More never wait for one sitting; it only keeps what was deleted meanwhile from piling up. */
private const val MAX_WAITING_REMINDERS = 50

/** The reminder time a sitting was started from; [slotId] is `null` for a practice without one. */
@Serializable
data class SittingSlot(val practiceId: Long, val slotId: Long?)

/**
 * A sitting that is to be started, [minutes] long. [practiceId] is the practice chosen for a free one; [date] is the
 * day it belongs to, if not the present one. For the rest see [Sitting].
 */
data class SittingPlan(
    val minutes: Int,
    val name: String? = null,
    val slot: SittingSlot? = null,
    val recorded: Boolean = false,
    val date: String? = null,
    val practiceId: Long? = null,
    val isOpen: Boolean = false,
    /** `null` for the general one. */
    val setup: SittingSetup? = null,
)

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
    /** When it is signalled before its end, on the clock of [endAt]; see [sittingMarks]. */
    val marks: List<Long> = emptyList(),
    /** The practice chosen before a free sitting. */
    val practiceId: Long? = null,
    /** A free sitting without one, which goes to the [OpenPractice]. */
    val isOpen: Boolean = false,
    /** As it was at the start; `null` from an earlier version. */
    val setup: SittingSetup? = null,
) {
    val isOver: Boolean get() = endAt <= elapsedMillis()

    /** This sitting as stopped now, with its whole minutes so far; `null` under one minute. */
    fun interruptedNow(): Sitting? {
        val left = endAt - elapsedMillis()
        val sat = ((minutes * MILLIS_PER_MINUTE - left) / MILLIS_PER_MINUTE).toInt()
        return if (sat < 1) null else copy(minutes = sat, interrupted = true)
    }
}

/** The practice of the free sittings; with `null` they are open ones. */
data class FreeChoice(val practiceId: Long?)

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
    private val mutableOpenText = MutableStateFlow<SittingText?>(null)
    private val mutableInterrupted = MutableStateFlow(read(KEY_INTERRUPTED, ONE))

    val running: StateFlow<Sitting?> = mutableRunning.asStateFlow()

    /** The text of the running sitting that is open; one at a time. Not kept on the disk. */
    val openText: StateFlow<SittingText?> = mutableOpenText.asStateFlow()

    /** Oldest first. */
    val unassigned: StateFlow<List<Sitting>> = mutableUnassigned.asStateFlow()

    val interrupted: StateFlow<Sitting?> = mutableInterrupted.asStateFlow()

    /** The length of the sitting that was started last; `null` before the first one. */
    var lastMinutes: Int? = disk.read(KEY_LAST_MINUTES)?.toIntOrNull()
        private set

    /** The row of the [OpenPractice], once it was found or added. */
    var openPracticeId: Long? = disk.read(KEY_OPEN_PRACTICE)?.toLongOrNull()
        set(value) {
            if (value == field) return
            disk.write(KEY_OPEN_PRACTICE, value?.toString())
            field = value
        }

    /** What was last chosen for the free sittings; `null` if nothing ever was. */
    var freeChoice: FreeChoice? = disk.read(KEY_FREE_CHOICE)?.let { FreeChoice(it.toLongOrNull()) }
        set(value) {
            disk.write(KEY_FREE_CHOICE, value?.let { it.practiceId?.toString() ?: "open" })
            field = value
        }

    fun setRunning(sitting: Sitting?) {
        if (sitting != null) {
            disk.write(KEY_LAST_MINUTES, sitting.minutes.toString())
            lastMinutes = sitting.minutes
        }
        write(KEY_RUNNING, ONE, sitting)
        mutableRunning.value = sitting
    }

    fun setOpenText(text: SittingText?) {
        mutableOpenText.value = text
    }

    fun setUnassigned(sittings: List<Sitting>) {
        write(KEY_UNASSIGNED, WAITING, sittings.ifEmpty { null })
        mutableUnassigned.value = sittings
    }

    fun setInterrupted(sitting: Sitting?) {
        write(KEY_INTERRUPTED, ONE, sitting)
        mutableInterrupted.value = sitting
    }

    /** The occurrences whose reminder came due during a sitting, and has not been dealt with since. */
    @get:Synchronized
    var waitingReminders: List<Long> = read(KEY_WAITING_REMINDERS, OCCURRENCES).orEmpty()
        private set

    @Synchronized
    fun hold(occurrenceId: Long) =
        setWaiting((waitingReminders - occurrenceId + occurrenceId).takeLast(MAX_WAITING_REMINDERS))

    @Synchronized
    fun forget(occurrenceId: Long) = setWaiting(waitingReminders - occurrenceId)

    private fun setWaiting(occurrences: List<Long>) {
        if (occurrences == waitingReminders) return
        write(KEY_WAITING_REMINDERS, OCCURRENCES, occurrences.ifEmpty { null })
        waitingReminders = occurrences
    }

    private fun <T> read(key: String, format: KSerializer<T>): T? = disk.read(key)?.let { json ->
        try {
            FORMAT.decodeFromString(format, json)
        } catch (_: SerializationException) {
            null
        }
    }

    private fun <T> write(key: String, format: KSerializer<T>, value: T?) =
        disk.write(key, value?.let { FORMAT.encodeToString(format, it) })
}
