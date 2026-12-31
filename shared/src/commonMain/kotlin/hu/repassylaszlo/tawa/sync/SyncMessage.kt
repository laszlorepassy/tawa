package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_MANTRA_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MAX_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.portability.ENTRY_STATUSES
import hu.repassylaszlo.tawa.portability.isDate
import hu.repassylaszlo.tawa.portability.isInstant
import hu.repassylaszlo.tawa.portability.isTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Raised when an older app could misunderstand what this one sends. Since 3 there are untimed practices and mantra
 * goals, since 4 the prayers are synced.
 */
const val SYNC_VERSION = 4

/**
 * The oldest version whose state can still be taken over: later ones only added to it. A state the relay kept from a
 * device that is not used any more must not stop the others.
 */
internal const val OLDEST_READABLE_VERSION = 2

/** What the devices say to each other, encrypted. Each message reaches all that are connected. */
@Serializable
sealed interface SyncMessage {
    /** The first words of everyone when one arrives. With the same [fingerprint] there is nothing more to say. */
    @Serializable
    @SerialName("hello")
    data class Hello(val version: Int, val fingerprint: String) : SyncMessage

    /** Everything the sender knows. Packed, years of records are a few hundred kilobytes. */
    @Serializable
    @SerialName("state")
    data class State(val version: Int, val items: List<SyncItem>) : SyncMessage

    /** For a device that shows its code but is not in sync with any other yet: [code] is of those it can join. */
    @Serializable
    @SerialName("invite")
    data class Invite(val code: String) : SyncMessage
}

internal suspend fun SyncSecret.seal(message: SyncMessage): ByteArray =
    seal(SYNC_JSON.encodeToString(SyncMessage.serializer(), message).encodeToByteArray())

internal suspend fun SyncSecret.openMessage(sealed: ByteArray): SyncMessage {
    val json = SYNC_JSON.parseToJsonElement(open(sealed).decodeToString())
    // The version first: a newer app may send what this one cannot read, and that must not be taken for rubbish and
    // written over.
    val version = (json as? JsonObject)?.get("version")?.let { (it as? JsonPrimitive)?.intOrNull }
    return if (version != null && version > SYNC_VERSION) {
        SyncMessage.State(version, emptyList())
    } else {
        SYNC_JSON.decodeFromJsonElement(SyncMessage.serializer(), json)
    }
}

/** Throws [IllegalArgumentException] if the app could not work with a value; nothing is taken over then. */
internal fun SyncMessage.State.toState(): SyncState {
    require(items.all(SyncItem::isValid)) { "The other device sent something unusable" }
    return items.associateBy { it.key }
}

@Suppress("CyclomaticComplexMethod") // A branch for each kind of content.
private fun SyncItem.isValid(): Boolean = when (val it = content) {
    null -> true
    is PracticeContent -> key.kind == SyncKind.PRACTICE && it.isValid()
    is AmountContent -> when (key.kind) {
        SyncKind.OFFSET -> true
        SyncKind.DAY -> isDate(key.day)
        else -> false
    }
    is SlotContent -> key.kind == SyncKind.SLOT && isTime(it.minuteOfDay) && isLength(it.timerMinutes)
    is PrayerContent -> key.kind == SyncKind.PRAYER
    is EntryContent -> (key.kind == SyncKind.ANSWER || key.kind == SyncKind.EXTRA) && it.isValid()
}

private fun PracticeContent.isValid(): Boolean =
    isInstant(createdAt) && (archivedAt == null || isDate(archivedAt)) && isLength(timerMinutes) &&
        (mantraGoal == null || mantraGoal in 1..MAX_MANTRA_GOAL) &&
        (weeklyGoal == null || weeklyGoal in MIN_WEEKLY_GOAL..MAX_WEEKLY_GOAL) &&
        dailyGoal in MIN_DAILY_GOAL..MAX_DAILY_GOAL && PracticeType.entries.any { it.name == practiceType }

private fun EntryContent.isValid(): Boolean =
    isDate(date) && isInstant(answeredAt) && status in ENTRY_STATUSES && (value ?: 0) >= 0 && (minutes ?: 0) >= 0 &&
        isTime(minuteOfDay ?: 0)

private fun isLength(minutes: Int?): Boolean = minutes == null || minutes in MIN_TIMER_MINUTES..MAX_TIMER_MINUTES
