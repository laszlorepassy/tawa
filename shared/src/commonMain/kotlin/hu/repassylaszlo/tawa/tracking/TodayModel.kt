package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.domain.WeekProgress
import hu.repassylaszlo.tawa.domain.goalWeek
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.domain.progressOn
import hu.repassylaszlo.tawa.domain.rollupDay
import hu.repassylaszlo.tawa.domain.weekProgressOn
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

data class TodayPracticeRow(
    val practiceId: Long,
    val practiceName: String,
    val dayStatus: DayStatus,
    val colorArgb: Int,
    val slots: List<TodaySlot>,
    val goal: DailyGoal = DailyGoal(),
    val done: Int = 0,
    /** Of a practice with a weekly goal only. */
    val week: WeekProgress? = null,
) {
    /** The goal of the day is met, or that of its week. */
    val goalMet: Boolean get() = dayStatus == DayStatus.ALL_COMPLETED || week?.met == true

    /** Nothing more can be done for today itself: done, or every time is answered. */
    val settledToday: Boolean get() = dayStatus == DayStatus.ALL_COMPLETED ||
        (slots.none { it.status == EntryStatus.UNKNOWN } && !asksBeyondSlots)

    /** Nothing more is asked of this practice today: a met week asks nothing either. */
    val settled: Boolean get() = week?.met == true || settledToday

    /** A practice without a timer may be wanted more times a day than it has reminder times. */
    private val asksBeyondSlots: Boolean get() = goal.type == PracticeType.UNTIMED && goal.target > slots.size
}

/**
 * [occurrenceId] is the open occurrence of this time, if any: an answer closes it. [value] is the number of malas
 * recorded, [minutes] the length of the sitting if it is known, [note] what the owner says of it.
 */
data class TodaySlot(
    val slotId: Long?,
    val minuteOfDay: Int?,
    val status: EntryStatus,
    val occurrenceId: Long?,
    val value: Int? = null,
    val minutes: Int? = null,
    val note: String? = null,
)

/** The day's data of all practices, for [buildTodayPracticeRow]. */
data class TodaySnapshot(
    val entriesToday: List<EntryEntity>,
    val unresolvedOccurrences: List<ReminderOccurrenceEntity>,
    val today: LocalDate,
    /** Those of the week of [today], itself included; only the weekly goals look at them. */
    val entriesWeek: List<EntryEntity> = entriesToday,
)

/** The entries of one day, and of the week it is in. */
data class DayAndWeek(val day: List<EntryEntity>, val week: List<EntryEntity>)

fun EntryDao.observeDayAndWeek(date: LocalDate): Flow<DayAndWeek> {
    val week = date.goalWeek()
    return combine(
        observeByDate(date.toString()),
        observeBetweenDates(week.start.toString(), week.endInclusive.toString()),
        ::DayAndWeek,
    )
}

/** One practice of Today: its day as [rollupDay] sees it, and each reminder time with its own answer. */
fun buildTodayPracticeRow(
    practice: Practice,
    slots: List<ReminderSlot>,
    snapshot: TodaySnapshot,
): TodayPracticeRow {
    val enabledSlots = slots.filter { it.enabled }
    val entries = snapshot.entriesToday.filter { it.practiceId == practice.id }
    val domainEntries = entries.map { it.toDomain() }
    val dayStatus = rollupDay(snapshot.today, practice.goal, domainEntries)

    // Those of this day only: the open ones span several days.
    val todayText = snapshot.today.toString()
    val practiceOccurrences = snapshot.unresolvedOccurrences.filter {
        it.practiceId == practice.id && it.scheduledDate == todayText
    }
    val slotRows = if (enabledSlots.isEmpty()) {
        listOf(
            toTodaySlot(
                slotId = null,
                minuteOfDay = null,
                entries = entries,
                occurrences = practiceOccurrences,
            ),
        )
    } else {
        enabledSlots.map { slot ->
            toTodaySlot(slot.id, slot.minuteOfDay, entries, practiceOccurrences)
        }
    }
    return TodayPracticeRow(
        practiceId = practice.id,
        practiceName = practice.name,
        dayStatus = dayStatus,
        colorArgb = practice.colorArgb,
        slots = slotRows,
        goal = practice.goal,
        done = practice.goal.progressOn(snapshot.today, domainEntries).done,
        week = practice.weeklyGoal?.let { days ->
            val ofWeek = snapshot.entriesWeek.filter { it.practiceId == practice.id }.map { it.toDomain() }
            practice.goal.weekProgressOn(snapshot.today, days, ofWeek)
        },
    )
}

private fun toTodaySlot(
    slotId: Long?,
    minuteOfDay: Int?,
    entries: List<EntryEntity>,
    occurrences: List<ReminderOccurrenceEntity>,
): TodaySlot {
    val storedSlotId = slotId ?: NO_SLOT
    val entry = entries.firstOrNull { it.slotId == storedSlotId }
    val occurrence = occurrences.firstOrNull { it.slotId == storedSlotId }
    return TodaySlot(
        slotId = slotId,
        minuteOfDay = minuteOfDay,
        status = entry?.let { EntryStatus.valueOf(it.status) } ?: EntryStatus.UNKNOWN,
        occurrenceId = occurrence?.id,
        value = entry?.value,
        minutes = entry?.minutes,
        note = entry?.note,
    )
}

/** What waits for an answer now comes first, then what does so later today, and last what is settled. */
fun orderTodayRows(
    rows: List<TodayPracticeRow>,
    today: LocalDate,
    zone: TimeZone,
    now: Instant,
): List<TodayPracticeRow> {
    val placements = rows.map { row -> row to row.placement(today, zone, now) }
    val nowRows = placements.mapNotNull { (row, p) -> (p as? RowPlacement.Now)?.let { row to it.minuteOfDay } }
        .sortedWith(compareBy(nullsFirst<Int>()) { (_, minute) -> minute })
        .map { (row, _) -> row }
    val laterRows = placements.mapNotNull { (row, p) -> (p as? RowPlacement.Later)?.let { row to it.at } }
        .sortedBy { (_, at) -> at }
        .map { (row, _) -> row }
    val doneRows = placements.mapNotNull { (row, p) -> (p as? RowPlacement.Done)?.let { row to it.minuteOfDay } }
        .sortedWith(compareBy(nullsFirst<Int>()) { (_, minute) -> minute })
        .map { (row, _) -> row }
    return nowRows + laterRows + doneRows
}

/** Now and Done start with what has no time; Later always has one. */
private sealed interface RowPlacement {
    data class Now(val minuteOfDay: Int?) : RowPlacement
    data class Later(val at: Instant) : RowPlacement
    data class Done(val minuteOfDay: Int?) : RowPlacement
}

private fun TodayPracticeRow.placement(today: LocalDate, zone: TimeZone, now: Instant): RowPlacement {
    val unanswered = slots.filterNot { it.isAnswered() }
    if (settled) {
        return RowPlacement.Done(slots.mapNotNull { it.minuteOfDay }.minOrNull())
    }
    val withActionableTime = unanswered.map { it to it.actionableInstant(today, zone) }
    val overdueOrUntimed = withActionableTime.filter { (_, at) -> at == null || at <= now }
    // Every time answered and still more wanted: that may be done now, at no particular time.
    return if (unanswered.isEmpty() || overdueOrUntimed.isNotEmpty()) {
        val untimed = unanswered.isEmpty() || overdueOrUntimed.any { (slot, _) -> slot.minuteOfDay == null }
        val minute = overdueOrUntimed.mapNotNull { (slot, _) -> slot.minuteOfDay }.minOrNull()
        RowPlacement.Now(minute.takeUnless { untimed })
    } else {
        // Whatever has no time was put under Now above, so there is always one here.
        RowPlacement.Later(withActionableTime.mapNotNull { (_, at) -> at }.min())
    }
}

private fun TodaySlot.isAnswered(): Boolean = status != EntryStatus.UNKNOWN

/**
 * Whether "Begin" is offered for this time: an open time of a timed practice, of today. Whether a reminder occurrence
 * is open does not matter: without one the sitting answers the time directly.
 */
fun TodaySlot.canBeginSitting(type: PracticeType, isPastDay: Boolean): Boolean =
    type == PracticeType.TIMED && !isPastDay && status == EntryStatus.UNKNOWN

/** `null` without a reminder time. */
private fun TodaySlot.actionableInstant(today: LocalDate, zone: TimeZone): Instant? =
    minuteOfDay?.let { today.atStartOfDayIn(zone) + it.minutes }
