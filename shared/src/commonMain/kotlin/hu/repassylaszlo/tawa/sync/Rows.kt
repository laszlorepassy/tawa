package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderSlotEntity
import hu.repassylaszlo.tawa.domain.model.EntryStatus

internal const val SOURCE_IN_APP = "IN_APP"
internal val COMPLETED = EntryStatus.COMPLETED.name

internal fun PracticeEntity.toContent() = PracticeContent(
    name = name,
    colorArgb = colorArgb,
    notes = notes,
    archived = archived,
    archivedAt = archivedAt,
    createdAt = createdAt,
    timerMinutes = timerMinutes,
    practiceType = practiceType,
    dailyGoal = dailyGoal,
    mantraOrder = mantraOrder,
    mantraGoal = mantraGoal,
    weeklyGoal = weeklyGoal,
)

internal fun PracticeContent.toEntity(id: Long, malaOffset: Int, looseMantras: Int) = PracticeEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    notes = notes,
    archived = archived,
    archivedAt = archivedAt,
    createdAt = createdAt,
    timerMinutes = timerMinutes,
    practiceType = practiceType,
    dailyGoal = dailyGoal,
    malaOffset = malaOffset,
    mantraOrder = mantraOrder,
    looseMantras = looseMantras,
    mantraGoal = mantraGoal,
    weeklyGoal = weeklyGoal,
)

internal fun SlotContent.toEntity(id: Long, practiceId: Long) =
    ReminderSlotEntity(id, practiceId, minuteOfDay, enabled, timerMinutes)

internal fun EntryEntity.toContent() = EntryContent(
    date = date,
    status = status,
    value = value,
    answeredAt = answeredAt,
    source = source,
    minutes = minutes,
    minuteOfDay = minuteOfDay,
    note = note,
)

internal fun EntryContent.toEntity(practiceId: Long, slotId: Long) = EntryEntity(
    practiceId = practiceId,
    date = date,
    slotId = slotId,
    status = status,
    value = value,
    answeredAt = answeredAt,
    source = source,
    minutes = minutes,
    minuteOfDay = minuteOfDay,
    note = note,
)
