package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.practice.PresetNames

/** Once deleted, these stay deleted; an answer can be given again. */
private val FINAL_KINDS = setOf(SyncKind.PRACTICE, SyncKind.SLOT, SyncKind.EXTRA)

/**
 * The later change wins. Two starting totals nobody touched since the pairing are as old as each other: then it is the
 * larger one, if any. The last line only makes every device choose the same.
 */
private val PREFERENCE = compareBy<SyncItem>(
    { it.content == null && it.key.kind in FINAL_KINDS },
    { it.at },
    // Except that something done must not be lost.
    { (it.content == null) != (it.key.kind == SyncKind.ANSWER) },
    { it.amount != 0 },
    { it.amount },
    { SYNC_JSON.encodeToString(SyncItem.serializer(), it) },
)

/** Two practices that are one, found on two devices under two names. */
private data class Twins(val kept: SyncItem, val dropped: SyncItem) {
    val areCopies: Boolean get() = kept.practice?.createdAt == dropped.practice?.createdAt
    val haveSameName: Boolean get() = kept.practice?.name == dropped.practice?.name
}

/**
 * Makes one state of what two devices know. The result does not depend on which device computes it, and merging again
 * changes nothing, so it does not matter how many times, in which order or through which others the devices hear of
 * each other.
 */
class SyncMerge(private val presets: PresetNames) {
    fun merge(mine: SyncState, theirs: SyncState): SyncState {
        val items = mutableMapOf<SyncKey, SyncItem>()
        (mine.values + theirs.values).forEach(items::offer)
        val twins = twins(mine, theirs)
        twins.forEach { items.unite(it) }
        items.followPractices()
        twins.forEach { items.chooseSlots(it, slotsOf(it.kept, mine, theirs), slotsOf(it.dropped, mine, theirs)) }
        items.dropCopies(items.moved(mine), items.moved(theirs))
        items.settleSlots()
        items.dropMalasOfCopies(twins.filterNot { it.areCopies }.map { it.kept.key.practice }.toSet(), mine, theirs)
        return items
    }

    /** The practice both had goes on under one name, and keeps the notes and the mantra goal whichever of them had. */
    private fun MutableMap<SyncKey, SyncItem>.unite(twins: Twins) {
        val (kept, dropped) = twins
        this[dropped.key] = dropped.removed(aliasOf = kept.key.practice)
        val united = kept.practice?.copy(
            notes = kept.practice?.notes ?: dropped.practice?.notes,
            mantraGoal = kept.practice?.mantraGoal ?: dropped.practice?.mantraGoal,
        )
        if (united != kept.practice) this[kept.key] = kept.changed(united)
    }

    /** The malas of [independent] practices were said apart, so those are not copies. */
    private fun MutableMap<SyncKey, SyncItem>.dropMalasOfCopies(
        independent: Set<String>,
        mine: SyncState,
        theirs: SyncState,
    ) {
        val (ofMine, ofTheirs) = moved(mine) to moved(theirs)
        ofKind(SyncKind.ORIGIN).groupBy({ it.key.practice }, { it.key })
            .filter { (practice, origins) ->
                practice !in independent && origins.none { it in ofMine && it in ofTheirs }
            }
            .keys.forEach { dropCopiedMalas(it, listOf(mine, theirs), ofMine, ofTheirs) }
    }

    /** The practices only one device has, paired with their likes on the other. */
    private fun twins(mine: SyncState, theirs: SyncState): List<Twins> {
        fun strangers(of: SyncState, to: SyncState) = of.ofKind(SyncKind.PRACTICE).filter {
            it.content != null && it.key !in to
        }
        val used = mutableSetOf<SyncKey>()
        return strangers(mine, theirs)
            .flatMap { one -> strangers(theirs, mine).filter { areAlike(one, it) }.map { ordered(one, it) } }
            .sortedWith(
                compareBy(
                    { !it.areCopies },
                    { !it.haveSameName },
                    { it.kept.key.practice },
                    { it.dropped.key.practice },
                ),
            )
            .filter { (kept, dropped) ->
                (kept.key !in used && dropped.key !in used).also { if (it) used += setOf(kept.key, dropped.key) }
            }
    }

    private fun ordered(one: SyncItem, other: SyncItem): Twins {
        val (kept, dropped) = listOf(one, other).sortedWith(
            compareBy({ it.practice?.createdAt }, { -it.at }, { it.key.practice }),
        )
        return Twins(kept, dropped)
    }

    private fun areAlike(one: SyncItem, other: SyncItem): Boolean {
        val a = one.practice ?: return false
        val b = other.practice ?: return false
        if (a.practiceType != b.practiceType) return false
        if (a.createdAt == b.createdAt) return true
        return a.archived == b.archived && (a.name == b.name || presetOf(a).let { it != null && it == presetOf(b) })
    }

    private fun presetOf(practice: PracticeContent) = presets.find(practice.name, practice.practiceType)

    /** The reminder times of a practice before it met its twin. */
    private fun slotsOf(practice: SyncItem, mine: SyncState, theirs: SyncState): Map<String, SlotContent> =
        (if (practice.key in mine) mine else theirs).ofKind(SyncKind.SLOT, practice.key.practice)
            .mapNotNull { item -> item.slot?.let { item.key.uid to it } }
            .toMap()

    /** Reminder times the user set replace the ones a preset came with; otherwise all of them stay. */
    private fun MutableMap<SyncKey, SyncItem>.chooseSlots(
        twins: Twins,
        kept: Map<String, SlotContent>,
        dropped: Map<String, SlotContent>,
    ) {
        val keptIsPreset = twins.kept.hasPresetSlots(kept)
        if (keptIsPreset == twins.dropped.hasPresetSlots(dropped)) return
        val chosen = if (keptIsPreset) dropped else kept
        if (chosen.isEmpty()) return
        ofKind(SyncKind.SLOT, twins.kept.key.practice).filter { it.content != null }.forEach {
            this[it.key] = it.changed(chosen[it.key.uid])
        }
    }

    private fun SyncItem.hasPresetSlots(slots: Map<String, SlotContent>): Boolean {
        val preset = practice?.let(::presetOf) ?: return false
        // Earlier versions made some of them longer.
        val times = slots.values.map { it.copy(timerMinutes = null) }.toSet()
        return times == preset.toSlots().map(ReminderSlot::toContent).toSet()
    }
}

private fun ReminderSlot.toContent() = SlotContent(minuteOfDay, enabled)

internal fun MutableMap<SyncKey, SyncItem>.offer(item: SyncItem) {
    val known = this[item.key]
    this[item.key] = if (known == null) item else maxOf(known, item, PREFERENCE)
}

/** The name [key] goes by now that some practices and reminder times are part of others. */
internal fun SyncState.current(key: SyncKey): SyncKey {
    val practice = follow(key.practice) { practiceKey(it) }
    fun slot(uid: String) = follow(uid) { SyncKey(SyncKind.SLOT, practice, it) }
    return when (key.kind) {
        SyncKind.SLOT -> key.copy(practice = practice, uid = slot(key.uid))
        SyncKind.ANSWER -> answerKey(practice, key.uid.substringBefore('/'), slot(key.answeredSlot))
        else -> key.copy(practice = practice)
    }
}

/** At most as many steps as there are items, should the names ever form a circle. */
private fun SyncState.follow(uid: String, key: (String) -> SyncKey): String =
    generateSequence(uid) { this[key(it)]?.aliasOf }.take(size + 1).last()

private fun SyncState.moved(state: SyncState): Set<SyncKey> = state.keys.mapTo(mutableSetOf()) { current(it) }

/** What belongs to a practice goes with it: into the one it became part of, or away. */
private fun MutableMap<SyncKey, SyncItem>.followPractices() {
    val children = values.filter { it.key.kind != SyncKind.PRACTICE && it.key.practice.isNotEmpty() }
    keys.removeAll(children.map { it.key }.toSet())
    children.forEach { item ->
        val practice = current(practiceKey(item.key.practice)).practice
        if (isLive(practiceKey(practice))) offer(item.copy(key = item.key.copy(practice = practice)))
    }
}

/**
 * When a backup of one device was loaded into the other, or one had already been in sync with the other before, both
 * have the same acts. Such a sitting has the same time to the millisecond, but it may have been moved from its reminder
 * time since. For malas see [dropCopiedMalas].
 */
private fun MutableMap<SyncKey, SyncItem>.dropCopies(mine: Set<SyncKey>, theirs: Set<SyncKey>) {
    values.filter { it.entry != null && it.entry?.value == null && (it.key in mine) != (it.key in theirs) }
        .groupBy { Triple(it.key.practice, it.entry?.date, it.entry?.answeredAt) }
        .values.filter { same -> same.any { it.key in mine } && same.any { it.key in theirs } }
        .forEach { same ->
            val kept = same.minWith(compareBy({ it.key.kind }, { it.key.uid }))
            (same - kept).forEach { this[it.key] = it.removed() }
        }
}

/** One reminder time at each time of the day, and answers only for those that exist. */
private fun MutableMap<SyncKey, SyncItem>.settleSlots() {
    ofKind(SyncKind.SLOT).filter { it.content != null }
        .groupBy { it.key.practice to it.slot?.minuteOfDay }
        .values.forEach { same ->
            val kept = same.minBy { it.key.uid }
            (same - kept).forEach { this[it.key] = it.removed(aliasOf = kept.key.uid) }
        }
    val answers = ofKind(SyncKind.ANSWER)
    keys.removeAll(answers.map { it.key }.toSet())
    answers.forEach { offer(it.copy(key = current(it.key))) }
    ofKind(SyncKind.ANSWER).forEach { closeWithoutSlot(it) }
}

/** What was done at a deleted reminder time stays as an extra, as in `PracticeRepository.deleteSlot`. */
private fun MutableMap<SyncKey, SyncItem>.closeWithoutSlot(answer: SyncItem) {
    val entry = answer.entry ?: return
    val slot = answer.key.answeredSlot
    if (slot == NO_SLOT_UID || isLive(SyncKey(SyncKind.SLOT, answer.key.practice, slot))) return
    if (entry.status == EntryStatus.COMPLETED.name) {
        offer(answer.copy(key = formerAnswerKey(answer.key)))
    }
    this[answer.key] = answer.removed()
}
