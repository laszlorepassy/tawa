package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.DoneEntry
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.domain.model.PracticeType
import kotlinx.datetime.LocalDate

/** What was done on one day. */
data class PracticeDay(val date: LocalDate, val practices: List<PracticeOfDay>)

/** One practice on one day: its timed [sittings], or its [malas]. */
data class PracticeOfDay(
    val practiceId: Long,
    val name: String,
    val colorArgb: Int,
    val type: PracticeType,
    val sittings: List<DoneSitting>,
    val malas: Int,
) {
    /** The sittings sat to the end. */
    val completed: Int get() = sittings.count { !it.interrupted }

    /** Of the sittings whose length is known, those stopped early too; `null` when none is. */
    val minutes: Int? get() = sittings.mapNotNull { it.minutes }.takeIf { it.isNotEmpty() }?.sum()
}

/**
 * [minuteOfDay] is the reminder time it answered; [extra] when it was beyond those, [interrupted] when it was
 * stopped early. [slotId] is that of its entry.
 */
data class DoneSitting(
    val minuteOfDay: Int?,
    val extra: Boolean,
    val minutes: Int?,
    val interrupted: Boolean = false,
    val note: String? = null,
    val slotId: Long = 0,
)

/** Every practice that was done, once, as on its latest day. */
fun List<PracticeDay>.practices(): List<PracticeOfDay> = flatMap { it.practices }.distinctBy { it.practiceId }

/** The days with only these practices, without the days that had none of them. */
fun List<PracticeDay>.onlyOf(practiceIds: Set<Long>): List<PracticeDay> =
    map { day -> day.copy(practices = day.practices.filter { it.practiceId in practiceIds }) }
        .filter { it.practices.isNotEmpty() }

/** Groups [entries] by day and practice, in the order they come. */
fun practiceDays(entries: List<DoneEntry>): List<PracticeDay> = entries.groupBy { it.date }.map { (date, ofDay) ->
    PracticeDay(LocalDate.parse(date), ofDay.groupBy { it.practiceId }.values.map(::practiceOfDay))
}

private fun practiceOfDay(entries: List<DoneEntry>): PracticeOfDay {
    val practice = entries.first()
    return PracticeOfDay(
        practiceId = practice.practiceId,
        name = practice.name,
        colorArgb = practice.colorArgb,
        type = practiceTypeOf(practice.practiceType),
        sittings = entries.map {
            DoneSitting(it.minuteOfDay, it.slotId < 0, it.minutes, it.interrupted, it.note, it.slotId)
        },
        malas = entries.sumOf { it.value ?: 0 },
    )
}
