package hu.repassylaszlo.tawa.core.data.mapper

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.NO_SLOT
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.domain.model.Entry
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Translation between Room entities and `:domain` types; no entity gets past this package. */

private const val ENTRY_STATUS_UNKNOWN_MESSAGE =
    "EntryStatus.UNKNOWN must never be persisted — without a row the answer is unknown."

fun PracticeEntity.toDomain(): Practice = Practice(
    id = id,
    name = name,
    colorArgb = colorArgb,
    notes = notes,
    archived = archived,
    archivedAt = archivedAt?.let(LocalDate::parse),
    createdAt = Instant.parse(createdAt),
    timerMinutes = timerMinutes,
    practiceType = practiceTypeOf(practiceType),
    dailyGoal = dailyGoal.coerceIn(MIN_DAILY_GOAL, MAX_DAILY_GOAL),
    mantraGoal = mantraGoal,
    weeklyGoal = weeklyGoal?.coerceIn(MIN_WEEKLY_GOAL, MAX_WEEKLY_GOAL),
)

/** An unknown name (a file or row from a newer version) falls back to a timed practice. */
fun practiceTypeOf(name: String): PracticeType =
    PracticeType.entries.firstOrNull { it.name == name } ?: PracticeType.TIMED

fun Practice.toEntity(): PracticeEntity = PracticeEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    notes = notes,
    archived = archived,
    archivedAt = archivedAt?.toString(),
    createdAt = createdAt.toString(),
    timerMinutes = timerMinutes,
    practiceType = practiceType.name,
    dailyGoal = dailyGoal,
    mantraGoal = mantraGoal,
    weeklyGoal = weeklyGoal,
)

fun ReminderSlotEntity.toDomain(): ReminderSlot = ReminderSlot(
    id = id,
    practiceId = practiceId,
    minuteOfDay = minuteOfDay,
    enabled = enabled,
)

fun ReminderSlot.toEntity(): ReminderSlotEntity = ReminderSlotEntity(
    id = id,
    practiceId = practiceId,
    minuteOfDay = minuteOfDay,
    enabled = enabled,
)

/** Converts the `0` sentinel back to `null`. */
fun EntryEntity.toDomain(): Entry {
    val status = EntryStatus.valueOf(status)
    require(status != EntryStatus.UNKNOWN) { ENTRY_STATUS_UNKNOWN_MESSAGE }
    return Entry(
        practiceId = practiceId,
        date = LocalDate.parse(date),
        slotId = if (slotId == NO_SLOT) null else slotId,
        status = status,
        value = value,
        answeredAt = Instant.parse(answeredAt),
        minutes = minutes,
    )
}

/** Converts `slotId = null` to the `0` sentinel and rejects [EntryStatus.UNKNOWN], which is never stored. */
fun Entry.toEntity(source: String): EntryEntity {
    require(status != EntryStatus.UNKNOWN) { ENTRY_STATUS_UNKNOWN_MESSAGE }
    return EntryEntity(
        practiceId = practiceId,
        date = date.toString(),
        slotId = slotId ?: NO_SLOT,
        status = status.name,
        value = value,
        answeredAt = requireNotNull(answeredAt) { "A persisted Entry must carry answeredAt." }.toString(),
        source = source,
        minutes = minutes,
    )
}
