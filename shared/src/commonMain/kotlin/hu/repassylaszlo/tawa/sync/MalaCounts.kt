@file:Suppress("MatchingDeclarationName")

package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.addTo

/** A practice, by its name, on a day. */
internal data class MalaDayKey(val practice: String, val date: String)

/** In [SyncKind.DAY], what several devices took away from a day beyond what it had. */
private const val MISSING = "missing"

/**
 * What to show as `PracticeEntity.malaOffset`. When several devices took back the same malas, more can be missing than
 * there were: that is taken from here, so the total stays right.
 */
fun SyncState.shownOffset(practice: String): Int = this[offsetKey(practice)].amount - missingMalas(practice)

fun SyncState.missingMalas(practice: String): Int =
    ofKind(SyncKind.DAY, practice).filter { it.key.daySource == MISSING }.sumOf { it.amount }

/** The malas said without a reminder, or at one deleted since, on each day. */
internal fun SyncState.malaDays(): Map<MalaDayKey, Int> {
    val days = mutableMapOf<MalaDayKey, Int>()
    values.forEach { item ->
        val (date, malas) = when (item.key.kind) {
            SyncKind.DAY -> item.key.day to item.amount
            SyncKind.EXTRA -> item.entry?.date to (item.entry?.value ?: return@forEach)
            else -> return@forEach
        }
        if (date != null) days.addTo(MalaDayKey(item.key.practice, date), malas)
    }
    return days
}

/**
 * Lets no day have less than nothing. It follows from the counts alone, so it does not matter that every device does
 * it.
 */
fun SyncState.settleMalas(): SyncState {
    val result = toMutableMap()
    result.malaDays().filterValues { it < 0 }.forEach { (day, malas) ->
        val key = dayKey(day.practice, day.date, MISSING)
        val missing = result[key].amount - malas
        // It only grows, so the largest is the latest.
        result[key] = SyncItem(key, missing.toLong(), AmountContent(missing))
    }
    return result
}

/**
 * Takes off what both sides have of the malas of [practice], when neither had heard of the other's: one was loaded
 * from a backup of the other, or joined again. Of each day the larger count stays. [before] are the two states as they
 * were, [mine] and [theirs] the names in them.
 */
internal fun MutableMap<SyncKey, SyncItem>.dropCopiedMalas(
    practice: String,
    before: List<SyncState>,
    mine: Set<SyncKey>,
    theirs: Set<SyncKey>,
) {
    val sides = ofKind(SyncKind.ORIGIN, practice).map { it.key }
        .partition { it in mine }.toList().filter { it.isNotEmpty() }
    if (sides.size < 2) return
    val newcomer = sides.minWith(compareBy({ it.size }, { side -> side.minOf { it.uid } })).minOf { it.uid }
    val source = "copied by $newcomer"

    dropCopiedAnswers(practice, mine, theirs)
    val largest = before.map { state -> state.allMalas { current(practiceKey(it)).practice } }
        .flatMap { it.entries }.groupBy({ it.key }, { it.value }).mapValues { (_, counts) -> counts.max() }
    val days = malaDays()
    allMalas { it }.filterKeys { it.practice == practice }.forEach { (day, malas) ->
        val copied = minOf(malas - (largest[day] ?: 0), days[day] ?: 0)
        if (copied > 0) offer(SyncItem(dayKey(practice, day.date, source), copied.toLong(), AmountContent(-copied)))
    }
}

/** The same answer may belong to a reminder time that was moved on one side. */
private fun MutableMap<SyncKey, SyncItem>.dropCopiedAnswers(
    practice: String,
    mine: Set<SyncKey>,
    theirs: Set<SyncKey>,
) {
    ofKind(SyncKind.ANSWER, practice)
        .filter { it.entry?.value != null && (it.key in mine) != (it.key in theirs) }
        .groupBy { it.entry?.date to it.entry?.value }.values
        .forEach { same ->
            val (kept, dropped) = same.sortedBy { it.key.uid }.partition { it.key in mine }.toList()
                .sortedBy { side -> side.firstOrNull()?.key?.uid.orEmpty() }
            dropped.take(kept.size).forEach { this[it.key] = it.removed() }
        }
}

/** [malaDays] with the answers to the reminders. [nameOf] tells what a practice is called now. */
private fun SyncState.allMalas(nameOf: (String) -> String): Map<MalaDayKey, Int> {
    val all = mutableMapOf<MalaDayKey, Int>()
    malaDays().forEach { (day, malas) -> all.addTo(day.copy(practice = nameOf(day.practice)), malas) }
    ofKind(SyncKind.ANSWER).forEach { answer ->
        val entry = answer.entry ?: return@forEach
        all.addTo(MalaDayKey(nameOf(answer.key.practice), entry.date), entry.value ?: 0)
    }
    return all
}
