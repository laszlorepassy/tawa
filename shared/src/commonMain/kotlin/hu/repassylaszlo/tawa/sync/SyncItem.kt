package hu.repassylaszlo.tawa.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class SyncKind {
    PRACTICE,

    /** `PracticeEntity.malaOffset`; apart from the practice, so that renaming one leaves it alone. */
    OFFSET,

    /**
     * Single mantras one device added, all of them since it began to sync; it can be negative. Together they tell how
     * many are loose and how many malas they fill, see [settleMalas].
     */
    LOOSE,
    SLOT,

    /**
     * Malas one device added to a day without a reminder, or took away if negative. Together with [FILLED] and the
     * malas of deleted reminder times they are those of the day, see [malaDays].
     */
    DAY,

    /** A mala that single mantras of several devices filled together. The first is `0`, the next `1` and so on. */
    FILLED,

    /** The answer of one reminder time on one day. */
    ANSWER,

    /** A sitting that answers no reminder time, or what was done at one deleted since. */
    EXTRA,
}

/** The name of a thing on every device. [practice] is that of the practice it is, or belongs to. */
@Serializable
data class SyncKey(val kind: SyncKind, val practice: String, val uid: String = "")

/**
 * The last known [content] of a thing, `null` when it is gone, and since when. For what is counted [at] is no time,
 * only the number of the change.
 */
@Serializable
data class SyncItem(
    val key: SyncKey,
    val at: Long,
    val content: SyncContent? = null,
    /** The practice or the reminder time this one became part of. */
    val aliasOf: String? = null,
) {
    fun removed(aliasOf: String? = null) = copy(at = at + 1, content = null, aliasOf = aliasOf)

    /** With another content, which has to win over the one before on every device. */
    fun changed(content: SyncContent?, now: Long = 0) = copy(at = maxOf(now, at + 1), content = content)
}

@Serializable
sealed interface SyncContent

@Serializable
@SerialName("practice")
data class PracticeContent(
    val name: String,
    val colorArgb: Int,
    val notes: String? = null,
    val archived: Boolean = false,
    val archivedAt: String? = null,
    val createdAt: String,
    val timerMinutes: Int,
    val practiceType: String,
    val dailyGoal: Int,
    val mantraOrder: Int? = null,
) : SyncContent

/** Of [SyncKind.OFFSET], [SyncKind.LOOSE] and [SyncKind.DAY]. */
@Serializable
@SerialName("amount")
data class AmountContent(val amount: Int) : SyncContent

@Serializable
@SerialName("slot")
data class SlotContent(val minuteOfDay: Int, val enabled: Boolean, val timerMinutes: Int? = null) : SyncContent

@Serializable
@SerialName("entry")
data class EntryContent(
    val date: String,
    val status: String,
    val value: Int? = null,
    val answeredAt: String,
    val source: String,
    val minutes: Int? = null,
    val minuteOfDay: Int? = null,
    val note: String? = null,
) : SyncContent

/** Everything one device knows. */
typealias SyncState = Map<SyncKey, SyncItem>

val SyncItem.practice: PracticeContent? get() = content as? PracticeContent
val SyncItem.slot: SlotContent? get() = content as? SlotContent
val SyncItem.entry: EntryContent? get() = content as? EntryContent
val SyncItem?.amount: Int get() = (this?.content as? AmountContent)?.amount ?: 0

fun practiceKey(practice: String) = SyncKey(SyncKind.PRACTICE, practice)

/** [slot] is the name of the reminder time, or [NO_SLOT_UID]. */
fun answerKey(practice: String, date: String, slot: String) = SyncKey(SyncKind.ANSWER, practice, "$date/$slot")

/** The same act has the same name wherever it is found, such as in a copy made with a backup. */
fun extraKey(practice: String, entry: EntryContent, ordinal: Int = 0) =
    SyncKey(SyncKind.EXTRA, practice, "${entry.date}/${entry.answeredAt}/$ordinal")

/** What an answer becomes when its reminder time is deleted. */
fun formerAnswerKey(answer: SyncKey) = SyncKey(SyncKind.EXTRA, answer.practice, "slot/${answer.uid}")

/** The reminder time of a [SyncKind.ANSWER]. */
val SyncKey.answeredSlot: String get() = uid.substringAfter('/')

const val NO_SLOT_UID = "0"

fun SyncState.ofKind(kind: SyncKind): List<SyncItem> = values.filter { it.key.kind == kind }

fun SyncState.isLive(key: SyncKey): Boolean = this[key]?.content != null

/** [source] is a device, or what else changes the number of the single mantras. */
fun looseKey(practice: String, source: String) = SyncKey(SyncKind.LOOSE, practice, source)

/** [source] as in [looseKey]. */
fun dayKey(practice: String, date: String, source: String) = SyncKey(SyncKind.DAY, practice, "$date/$source")

/** The date of a [SyncKind.DAY], and whose count it is. */
val SyncKey.day: String get() = uid.substringBefore('/')
val SyncKey.daySource: String get() = uid.substringAfter('/')

fun filledKey(practice: String, number: Int) = SyncKey(SyncKind.FILLED, practice, number.toString())

fun offsetKey(practice: String) = SyncKey(SyncKind.OFFSET, practice)

internal val SYNC_JSON = Json { ignoreUnknownKeys = true }
