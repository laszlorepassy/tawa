package hu.repassylaszlo.tawa.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil

/** The time of the come-back reminder where no reminder time is set: 09:00, in minutes since midnight. */
const val COME_BACK_DEFAULT_MINUTE = 540

/** From 21:00 it waits for the next day, unless the owner's own reminder time is that late. */
private const val LATEST_MINUTE = 1260

/** What decides whether the come-back reminder sounds. */
data class ComeBack(
    /** After how many whole days with nothing done; `null` while it is off. */
    val afterDays: Int?,
    /** The last day anything was done in any practice; `null` if nothing ever was. */
    val lastDone: LocalDate?,
    /** The day it last sounded. */
    val lastSounded: LocalDate?,
    /** Whether there is a practice that is not archived. */
    val hasPractice: Boolean,
    /** The minute of the day it sounds at, at the earliest. */
    val minute: Int = COME_BACK_DEFAULT_MINUTE,
)

/** Once after the days missed; then not again before something is done after it sounded. */
fun ComeBack.isDue(now: LocalDateTime): Boolean {
    if (afterDays == null || lastDone == null || !hasPractice) return false
    // Neither the day it was last done nor today is a whole day missed.
    val missed = lastDone.daysUntil(now.date) - 1
    val hasSounded = lastSounded != null && lastSounded > lastDone
    val isTime = now.minuteOfDay >= minute && (now.minuteOfDay < LATEST_MINUTE || minute >= LATEST_MINUTE)
    return !hasSounded && missed >= afterDays && isTime
}
