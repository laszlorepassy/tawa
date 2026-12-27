package hu.repassylaszlo.tawa.core.data.dao

import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/*
 * Malas belong to a day, and no finer time of them is kept here: those said without a reminder are one row a day, and
 * `answeredAt` of every row with malas is the start of its day. When they were recorded only `MalaLog` knows.
 */

/** `EntryEntity.answeredAt` of the malas of [date]. */
fun malaTime(date: LocalDate): String = date.atStartOfDayIn(TimeZone.UTC).toString()

/** The row of the malas said without a reminder. A sitting without a reminder has no value. */
val EntryEntity.isMalaDay: Boolean get() = slotId < 0 && value != null

/** Adds [malas], or takes them away if negative, on top of what the reminders of the day were answered with. */
suspend fun EntryDao.addMalas(practiceId: Long, date: LocalDate, malas: Int) {
    val known = findByPracticeAndDate(practiceId, date.toString()).filter { it.isMalaDay }.sumOf { it.value ?: 0 }
    writeMalaDay(practiceId, date, known + malas)
}

/** Makes the malas of [date] [total]. The answers to reminders are lowered only if they alone are more. */
suspend fun EntryDao.setMalasOfDay(practiceId: Long, date: LocalDate, total: Int) {
    val answers = findByPracticeAndDate(practiceId, date.toString())
        .filter { !it.isMalaDay && it.status == EntryStatus.COMPLETED.name && it.value != null }
    var surplus = answers.sumOf { it.value ?: 0 } - total
    writeMalaDay(practiceId, date, -surplus)
    answers.sortedByDescending { it.slotId }.forEach { answer ->
        val malas = answer.value ?: 0
        val taken = surplus.coerceIn(0, malas)
        surplus -= taken
        when (taken) {
            0 -> Unit
            malas -> deleteByPracticeDateSlot(practiceId, answer.date, answer.slotId)
            else -> upsert(answer.copy(value = malas - taken))
        }
    }
}

private suspend fun EntryDao.writeMalaDay(practiceId: Long, date: LocalDate, malas: Int) {
    val day = findByPracticeAndDate(practiceId, date.toString()).firstOrNull { it.isMalaDay }
    when {
        malas > 0 -> upsert(
            EntryEntity(
                practiceId = practiceId,
                date = date.toString(),
                slotId = day?.slotId ?: nextExtraSlotId(practiceId, date.toString()),
                status = EntryStatus.COMPLETED.name,
                value = malas,
                answeredAt = malaTime(date),
                source = "IN_APP",
                note = day?.note,
            ),
        )
        day != null -> deleteByPracticeDateSlot(practiceId, day.date, day.slotId)
    }
}
