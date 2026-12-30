package hu.repassylaszlo.tawa.portability

import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.dao.malaTime
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_MANTRA_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MAX_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import hu.repassylaszlo.tawa.tracking.MANTRAS_PER_MALA
import kotlinx.datetime.LocalDate

/** Translation between Room entities and the backup file. */

fun PracticeEntity.toBackup(slots: List<BackupSlot>, entries: List<BackupEntry>) =
    BackupPractice(
        id = id,
        name = name,
        colorArgb = colorArgb,
        notes = notes,
        archived = archived,
        archivedAt = archivedAt,
        createdAt = createdAt,
        slots = slots,
        entries = entries,
        timerMinutes = timerMinutes,
        practiceType = practiceType,
        dailyGoal = dailyGoal,
        malaOffset = malaOffset,
        mantraOrder = mantraOrder,
        looseMantras = looseMantras,
        mantraGoal = mantraGoal,
        weeklyGoal = weeklyGoal,
    )

/** `id = 0` lets Room give a new id; those of the file are never reused. */
fun BackupPractice.toEntity(): PracticeEntity = PracticeEntity(
    id = 0,
    name = name,
    colorArgb = colorArgb,
    notes = notes,
    archived = archived,
    archivedAt = archivedAt,
    createdAt = createdAt,
    timerMinutes = timerMinutes.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES),
    practiceType = practiceTypeOf(practiceType).name,
    dailyGoal = dailyGoal.coerceIn(MIN_DAILY_GOAL, MAX_DAILY_GOAL),
    malaOffset = malaOffset,
    mantraOrder = mantraOrder,
    looseMantras = looseMantras.coerceIn(0, MANTRAS_PER_MALA - 1),
    mantraGoal = mantraGoal?.takeIf { it > 0 }?.coerceAtMost(MAX_MANTRA_GOAL),
    weeklyGoal = weeklyGoal?.takeIf { it > 0 }?.coerceAtMost(MAX_WEEKLY_GOAL),
)

fun ReminderSlotEntity.toBackup(): BackupSlot =
    BackupSlot(id = id, minuteOfDay = minuteOfDay, enabled = enabled)

fun BackupSlot.toEntity(practiceId: Long): ReminderSlotEntity = ReminderSlotEntity(
    id = 0,
    practiceId = practiceId,
    minuteOfDay = minuteOfDay,
    enabled = enabled,
)

/** Converts the `0` sentinel to `null`. */
fun EntryEntity.toBackup(): BackupEntry = BackupEntry(
    date = date,
    slotId = if (slotId == NO_SLOT) null else slotId,
    status = status,
    value = value,
    answeredAt = answeredAt,
    source = source,
    minutes = minutes,
    minuteOfDay = minuteOfDay,
    note = note,
)

/** The practice's entries as rows of [practiceId]; [slotIds] gives the new id of each slot of the file. */
fun BackupPractice.entryEntities(practiceId: Long, slotIds: Map<Long, Long>): List<EntryEntity> {
    val times = slots.associate { it.id to it.minuteOfDay }
    return withoutOrphans().entries.map { entry ->
        val slotId = entry.slotId ?: NO_SLOT
        EntryEntity(
            practiceId = practiceId,
            date = entry.date,
            slotId = slotIds[slotId] ?: slotId,
            status = entry.status,
            value = entry.value,
            answeredAt = entry.answeredAt,
            source = entry.source,
            minutes = entry.minutes,
            minuteOfDay = entry.minuteOfDay ?: times[slotId],
            note = entry.note,
        )
    }.withMalasByDay()
}

/** Older files have a time in the malas, and a row for each time some were said. */
private fun List<EntryEntity>.withMalasByDay(): List<EntryEntity> {
    val (days, others) = map { entry ->
        if (entry.value == null) {
            entry
        } else {
            entry.copy(answeredAt = malaTime(LocalDate.parse(entry.date)), minuteOfDay = null)
        }
    }.partition { it.isMalaDay }
    return others + days.groupBy { it.date }.values.map { day ->
        day.maxBy { it.slotId }.copy(value = day.sumOf { it.value ?: 0 })
    }
}

/**
 * An entry whose reminder time is not in the file belongs to no slot. What was done is kept as an extra of its day; its
 * "No" and "Skip" mean nothing without the time.
 */
private fun BackupPractice.withoutOrphans(): BackupPractice {
    val known = slots.map { it.id }.toSet()
    val (orphans, kept) = entries.partition { (it.slotId ?: NO_SLOT) > NO_SLOT && it.slotId !in known }
    val lowest = kept.groupBy { it.date }
        .mapValues { (_, day) -> minOf(day.minOf { it.slotId ?: NO_SLOT }, NO_SLOT) }
        .toMutableMap()
    val extras = orphans.filter { it.status == EntryStatus.COMPLETED.name }.map { entry ->
        val extraId = (lowest[entry.date] ?: NO_SLOT) - 1
        lowest[entry.date] = extraId
        entry.copy(slotId = extraId)
    }
    return copy(entries = kept + extras)
}
