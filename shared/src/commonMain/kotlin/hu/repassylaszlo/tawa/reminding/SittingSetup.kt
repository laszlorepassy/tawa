package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Where an earlier version kept the setup of the open sittings; see [OpenPractice.adoptSetup]. */
const val OPEN_SETUP_KEY = "open"

/** Where the setup of the free timer is kept, its length too. */
const val FREE_SETUP_KEY = "free"

/** Where the setup of this practice is kept. Unlike its id, it is the same after a backup is restored. */
val Practice.setupKey: String get() = createdAt.toString()

/** What another version stored: what is unknown here is left out. */
private val FORMAT = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
private val OWN = MapSerializer(String.serializer(), SetupChoices.serializer())

/** How a sitting is signalled, and which texts go with it. Stored with the running one: the names cannot change. */
@Serializable
data class SittingSetup(
    val signal: SittingSignal = SittingSignal.CHIME,
    /** Whether the PC sounds the start and the end; it has no [signal]. */
    val isHeardOnPc: Boolean = true,
    val startSound: GongSound = GongSound.SMALL_BOWL,
    val endSound: GongSound = GongSound.SMALL_BOWL,
    val intervalGong: IntervalGong = IntervalGong.OFF,
    val opening: Boolean = false,
    val dedication: Boolean = false,
) {
    fun sound(moment: SittingMoment): GongSound = if (moment == SittingMoment.START) startSound else endSound

    fun shows(text: SittingText): Boolean = if (text == SittingText.OPENING) opening else dedication

    fun cue(moment: SittingMoment) = SittingCue(signal, sound(moment), isHeardOnPc)
}

/**
 * What was chosen of a [SittingSetup], `null` for the rest. One is kept for each practice; the names are stored.
 */
@Serializable
data class SetupChoices(
    /** That of the free timer; for a practice only from an earlier version, by now it has it itself: [SlotSittings]. */
    val minutes: Int? = null,
    /** The length the practice itself had when [minutes] was chosen. */
    val practiceMinutes: Int? = null,
    val signal: SittingSignal? = null,
    val isHeardOnPc: Boolean? = null,
    val startSound: GongSound? = null,
    val endSound: GongSound? = null,
    val intervalGong: IntervalGong? = null,
    val opening: Boolean? = null,
    val dedication: Boolean? = null,
) {
    /** These with the [later] ones. */
    operator fun plus(later: SetupChoices) = SetupChoices(
        minutes = later.minutes ?: minutes,
        practiceMinutes = later.practiceMinutes ?: practiceMinutes,
        signal = later.signal ?: signal,
        isHeardOnPc = later.isHeardOnPc ?: isHeardOnPc,
        startSound = later.startSound ?: startSound,
        endSound = later.endSound ?: endSound,
        intervalGong = later.intervalGong ?: intervalGong,
        opening = later.opening ?: opening,
        dedication = later.dedication ?: dedication,
    )

    fun shows(text: SittingText): Boolean? = if (text == SittingText.OPENING) opening else dedication

    /** These with [isShown] for [text]; `null` leaves it to the general setup. */
    fun with(text: SittingText, isShown: Boolean?) =
        if (text == SittingText.OPENING) copy(opening = isShown) else copy(dedication = isShown)

    fun over(general: SittingSetup) = SittingSetup(
        signal = signal ?: general.signal,
        isHeardOnPc = isHeardOnPc ?: general.isHeardOnPc,
        startSound = startSound ?: general.startSound,
        endSound = endSound ?: general.endSound,
        intervalGong = intervalGong ?: general.intervalGong,
        opening = opening ?: general.opening,
        dedication = dedication ?: general.dedication,
    )

    companion object {
        fun ofSound(moment: SittingMoment, sound: GongSound) =
            if (moment == SittingMoment.START) SetupChoices(startSound = sound) else SetupChoices(endSound = sound)

        fun ofText(text: SittingText, isShown: Boolean) =
            if (text == SittingText.OPENING) SetupChoices(opening = isShown) else SetupChoices(dedication = isShown)
    }
}

/** The [general] setup, and what was chosen for single practices on the timer, by their [setupKey]. */
data class SittingSetups(
    val general: SittingSetup = SittingSetup(),
    val own: Map<String, SetupChoices> = emptyMap(),
) {
    /** `null` is the general one. */
    fun of(key: String?): SittingSetup = own[key.orEmpty()]?.over(general) ?: general

    /** The length of the next sitting on the free timer, the last one that was chosen. */
    val freeMinutes: Int get() = own[FREE_SETUP_KEY]?.minutes?.takeIf { it > 0 } ?: DEFAULT_TIMER_MINUTES

    /**
     * The length an earlier version kept for [practice] here; `null` if that of the practice was changed since then.
     */
    fun chosenLength(practice: Practice): Int? = own[practice.setupKey]
        ?.takeIf { it.practiceMinutes == practice.timerMinutes }
        ?.minutes?.takeIf { it > 0 }
}

internal fun Map<String, SetupChoices>.toText(): String = FORMAT.encodeToString(OWN, this)

/** None if [text] cannot be read. */
internal fun practiceSetups(text: String?): Map<String, SetupChoices> = try {
    text?.let { FORMAT.decodeFromString(OWN, it) }.orEmpty()
} catch (_: SerializationException) {
    emptyMap()
}
