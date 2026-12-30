package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.reminding.FREE_SETUP_KEY
import hu.repassylaszlo.tawa.reminding.GENERAL_SCOPE
import hu.repassylaszlo.tawa.reminding.Prayers
import hu.repassylaszlo.tawa.reminding.SittingText
import kotlin.time.Instant

private const val WORDING = "wording/"
private const val FREE = "free/"

/** The [setupKey][hu.repassylaszlo.tawa.reminding.setupKey] of a stored practice. */
private fun setupKeyOf(createdAt: String) = Instant.parse(createdAt).toString()

/** What the items of the prayers are to say. [names] are those of the practices by row id. */
internal fun Prayers.toContents(
    practices: List<PracticeEntity>,
    names: Map<Long, String>,
): Map<SyncKey, PrayerContent> {
    val byScope = practices.mapNotNull { row -> names[row.id]?.let { setupKeyOf(row.createdAt) to it } }.toMap()
    val switches = shown.mapNotNull { (place, isShown) ->
        val (scope, text) = place
        val key: SyncKey? = when (scope) {
            GENERAL_SCOPE -> SyncKey(SyncKind.PRAYER, "", text.name)
            FREE_SETUP_KEY -> SyncKey(SyncKind.PRAYER, "", FREE + text.name)
            // What is left of a practice deleted since is nobody's.
            else -> byScope[scope]?.let { SyncKey(SyncKind.PRAYER, it, text.name) }
        }
        key?.let { it to PrayerContent(isShown = isShown) }
    }
    val texts = wordings.map { (text, own) ->
        SyncKey(SyncKind.PRAYER, "", WORDING + text.name) to PrayerContent(wording = own)
    }
    return (switches + texts).toMap()
}

/** The prayers as [this] state has them. */
internal fun SyncState.toPrayers(): Prayers {
    val shown = mutableMapOf<Pair<String, SittingText>, Boolean>()
    val wordings = mutableMapOf<SittingText, String>()
    ofKind(SyncKind.PRAYER).forEach { item ->
        val content = item.content as? PrayerContent ?: return@forEach
        val (practice, uid) = item.key.practice to item.key.uid
        // A later version may know of more texts.
        val text = SittingText.entries.firstOrNull { it.name == uid.substringAfter('/') } ?: return@forEach
        val scope = when {
            practice.isNotEmpty() -> this[practiceKey(practice)]?.practice?.createdAt?.let(::setupKeyOf)
            uid.startsWith(FREE) -> FREE_SETUP_KEY
            else -> GENERAL_SCOPE
        } ?: return@forEach
        content.wording?.let { wordings[text] = it }
        content.isShown?.let { shown[scope to text] = it }
    }
    return Prayers(shown, wordings)
}
