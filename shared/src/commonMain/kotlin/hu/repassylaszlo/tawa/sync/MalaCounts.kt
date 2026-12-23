@file:Suppress("MatchingDeclarationName")

package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.dao.malaTime
import hu.repassylaszlo.tawa.tracking.MANTRAS_PER_MALA
import java.time.LocalDate

/** A practice, by its name, on a day. */
internal data class MalaDayKey(val practice: String, val date: String)

/** In [SyncKind.DAY], what several devices took away from a day beyond what it had. */
private const val MISSING = "missing"

/** All the single mantras of [practice], also those that filled malas together. */
fun SyncState.looseOf(practice: String): Int =
    values.sumOf { if (it.key.kind == SyncKind.LOOSE && it.key.practice == practice) it.amount else 0 }

/** The number of single mantras to show. */
fun SyncState.shownLoose(practice: String): Int = Math.floorMod(looseOf(practice), MANTRAS_PER_MALA)

/**
 * What to show as `PracticeEntity.malaOffset`. When several devices took back the same malas, more can be missing than
 * there were: that is taken from here, so the total stays right.
 */
fun SyncState.shownOffset(practice: String): Int = this[offsetKey(practice)].amount - missingMalas(practice)

fun SyncState.missingMalas(practice: String): Int {
    val ofDays = values.sumOf {
        if (it.key.kind == SyncKind.DAY && it.key.practice == practice && it.key.daySource == MISSING) it.amount else 0
    }
    return ofDays - minOf(0, Math.floorDiv(looseOf(practice), MANTRAS_PER_MALA))
}

/** The malas said without a reminder, or at one deleted since, on each day. */
internal fun SyncState.malaDays(): Map<MalaDayKey, Int> {
    val days = mutableMapOf<MalaDayKey, Int>()
    values.forEach { item ->
        val (date, malas) = when (item.key.kind) {
            SyncKind.DAY -> item.key.day to item.amount
            SyncKind.FILLED, SyncKind.EXTRA -> item.entry?.date to (item.entry?.value ?: return@forEach)
            else -> return@forEach
        }
        if (date != null) days.merge(MalaDayKey(item.key.practice, date), malas, Int::plus)
    }
    return days
}

/**
 * Makes a [SyncKind.FILLED] of every full mala of single mantras, and lets no day have less than nothing. All of it
 * follows from the counts alone, so it does not matter that every device does it.
 */
fun SyncState.settleMalas(today: LocalDate): SyncState {
    val result = toMutableMap()
    val filled = ofKind(SyncKind.FILLED).groupBy { it.key.practice }
    val entry = EntryContent(today.toString(), COMPLETED, value = 1, answeredAt = malaTime(today), SOURCE_IN_APP)
    ofKind(SyncKind.LOOSE).map { it.key.practice }.distinct().forEach { practice ->
        val malas = Math.floorDiv(looseOf(practice), MANTRAS_PER_MALA)
        for (number in 0 until malas) {
            val key = filledKey(practice, number)
            if (!isLive(key)) result[key] = this[key]?.changed(entry) ?: SyncItem(key, 0, entry)
        }
        filled[practice].orEmpty().filter { it.content != null && it.key.uid.toInt() >= malas }
            .forEach { result[it.key] = it.changed(null) }
    }
    result.malaDays().filterValues { it < 0 }.forEach { (day, malas) ->
        val key = dayKey(day.practice, day.date, MISSING)
        val missing = result[key].amount - malas
        // It only grows, so the largest is the latest.
        result[key] = SyncItem(key, missing.toLong(), AmountContent(missing))
    }
    return result
}

/**
 * Takes off what both sides have of the mantras of [practice], when neither had heard of the other's: one was loaded
 * from a backup of the other, or joined again. Of each day the larger count stays. [before] are the two states as they
 * were, [mine] and [theirs] the names in them.
 */
internal fun MutableMap<SyncKey, SyncItem>.dropCopiedMalas(
    practice: String,
    before: List<SyncState>,
    mine: Set<SyncKey>,
    theirs: Set<SyncKey>,
) {
    val sides = ofKind(SyncKind.LOOSE).filter { it.key.practice == practice }
        .partition { it.key in mine }.toList().filter { it.isNotEmpty() }
    if (sides.size < 2) return
    val newcomer = sides.minWith(compareBy({ it.size }, { side -> side.minOf { it.key.uid } })).minBy { it.key.uid }
    val source = "copied by ${newcomer.key.uid}"
    val both = sides.minOf { side -> Math.floorMod(side.sumOf { it.amount }, MANTRAS_PER_MALA) }
    if (both > 0) offer(SyncItem(looseKey(practice, source), newcomer.at, AmountContent(-both)))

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
    ofKind(SyncKind.ANSWER)
        .filter { it.key.practice == practice && it.entry?.value != null && (it.key in mine) != (it.key in theirs) }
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
    malaDays().forEach { (day, malas) -> all.merge(day.copy(practice = nameOf(day.practice)), malas, Int::plus) }
    ofKind(SyncKind.ANSWER).forEach { answer ->
        val entry = answer.entry ?: return@forEach
        all.merge(MalaDayKey(nameOf(answer.key.practice), entry.date), entry.value ?: 0, Int::plus)
    }
    return all
}
