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
     * That a device had the practice on its own when it began to sync, or made it since. It has no content. When two
     * meet that have none of these in common, neither had heard of the other's malas, see [dropCopiedMalas].
     */
    ORIGIN,
    SLOT,

    /**
     * Malas one device added to a day without a reminder, or took away if negative. Together with the malas of deleted
     * reminder times they are those of the day, see [malaDays]. The mantras below a full mala are not synced: they stay
     * on the device that counted them.
     */
    DAY,

    /** The answer of one reminder time on one day. */
    ANSWER,

    /** A sitting that answers no reminder time, or what was done at one deleted since. */
    EXTRA,

    /**
     * Whether a sitting has one of the prayers, in a practice, or with an empty name in general or on the free timer;
     * or the owner's wording of one.
     */
    PRAYER,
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
    val mantraGoal: Int? = null,
    val weeklyGoal: Int? = null,
) : SyncContent

/** Of [SyncKind.OFFSET] and [SyncKind.DAY]. */
@Serializable
@SerialName("amount")
data class AmountContent(val amount: Int) : SyncContent

/**
 * [timerMinutes] is only passed on: devices with an earlier version may still give a reminder time a length of its own.
 */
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

/** Of [SyncKind.PRAYER]: one of the two. */
@Serializable
@SerialName("prayer")
data class PrayerContent(val isShown: Boolean? = null, val wording: String? = null) : SyncContent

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

fun SyncState.ofKind(kind: SyncKind, practice: String): List<SyncItem> =
    values.filter { it.key.kind == kind && it.key.practice == practice }

fun SyncState.isLive(key: SyncKey): Boolean = this[key]?.content != null

fun originKey(practice: String, device: String) = SyncKey(SyncKind.ORIGIN, practice, device)

/** [source] is a device, or what else changes the number of the malas. */
fun dayKey(practice: String, date: String, source: String) = SyncKey(SyncKind.DAY, practice, "$date/$source")

/** The date of a [SyncKind.DAY], and whose count it is. */
val SyncKey.day: String get() = uid.substringBefore('/')
val SyncKey.daySource: String get() = uid.substringAfter('/')

fun offsetKey(practice: String) = SyncKey(SyncKind.OFFSET, practice)

internal val SYNC_JSON = Json { ignoreUnknownKeys = true }
