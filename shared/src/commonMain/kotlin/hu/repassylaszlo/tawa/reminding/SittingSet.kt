package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.domain.model.Practice
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What another version saved: what is unknown here is left out, or gets its default. */
private val FORMAT = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
private val SETS = ListSerializer(SittingSet.serializer())

/** How a sitting is signalled and what it is accompanied by. Stored: neither the names nor the defaults can change. */
@Serializable
data class SittingSetup(
    val signal: SittingSignal = SittingSignal.CHIME,
    /** Whether the PC sounds the start and the end; it has no [signal]. */
    val isHeardOnPc: Boolean = true,
    val startSound: GongSound = GongSound.SMALL_BOWL,
    val endSound: GongSound = GongSound.SMALL_BOWL,
    val intervalGong: IntervalGong = IntervalGong.OFF,
    val opening: SittingTextChoice = SittingTextChoice(),
    val dedication: SittingTextChoice = SittingTextChoice(),
)

/** The timer as its owner saved it under a [name]. A practice has another id after a backup is restored. */
@Serializable
data class SittingSet(
    val name: String,
    val minutes: Int,
    val practiceId: Long? = null,
    val practiceName: String? = null,
    val setup: SittingSetup = SittingSetup(),
) {
    /** Its practice among the [practices] of now; `null` without one, or if it was deleted. */
    fun practiceAmong(practices: List<Practice>): Practice? = practiceName?.let { name ->
        val sameName = practices.filter { it.name == name }
        sameName.find { it.id == practiceId } ?: sameName.firstOrNull()
    }
}

internal fun List<SittingSet>.toText(): String = FORMAT.encodeToString(SETS, this)

/** None if [text] cannot be read. */
internal fun sittingSets(text: String?): List<SittingSet> = try {
    text?.let { FORMAT.decodeFromString(SETS, it) }.orEmpty()
} catch (_: SerializationException) {
    emptyList()
}
