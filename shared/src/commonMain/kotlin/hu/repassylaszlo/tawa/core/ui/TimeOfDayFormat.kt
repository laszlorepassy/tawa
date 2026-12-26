package hu.repassylaszlo.tawa.core.ui

import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.halfOfDay
import kotlinx.datetime.LocalTime

private const val MINUTES_PER_HOUR = 60
private const val HOURS_OF_HALF = 12

class TimeOfDayFormat(
    /** Also what Material's `TimePickerState` needs. */
    val is24Hour: Boolean,
    private val locale: AppLocale,
) {
    /** [minuteOfDay] is minutes since midnight, `0..1439`. */
    fun format(minuteOfDay: Int): String =
        format(LocalTime(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR))

    /**
     * `21:05` and `08:00`, or by halves of the day `9:15 PM`, not `09:15 PM`. Hungarian puts the half first:
     * `de. 9:15`.
     */
    fun format(time: LocalTime): String {
        val minute = twoDigits(time.minute)
        if (is24Hour) return "${twoDigits(time.hour)}:$minute"
        val half = halfOfDay(isAfternoon = time.hour >= HOURS_OF_HALF, locale)
        val hour = (time.hour % HOURS_OF_HALF).let { if (it == 0) HOURS_OF_HALF else it }
        return if (locale.language == "hu") "$half $hour:$minute" else "$hour:$minute $half"
    }

    private fun twoDigits(number: Int) = number.toString().padStart(2, '0')
}
