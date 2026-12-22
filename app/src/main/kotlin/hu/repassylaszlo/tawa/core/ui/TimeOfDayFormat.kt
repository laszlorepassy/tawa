package hu.repassylaszlo.tawa.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MINUTES_PER_HOUR = 60

/** Both halves always two digits: `21:05`, never `21:5`, and `08:00`, never `8:0`. */
private const val PATTERN_24_HOUR = "HH:mm"

/** `9:15 PM`, not `09:15 PM`. */
private const val PATTERN_12_HOUR = "h:mm a"

/** Hungarian puts the day period first: `de. 9:15`. */
private const val PATTERN_12_HOUR_HUNGARIAN = "a h:mm"

class TimeOfDayFormat(
    /** Also what Material's `TimePickerState` needs. */
    val is24Hour: Boolean,
    locale: Locale,
) {
    private val formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern(
            when {
                is24Hour -> PATTERN_24_HOUR
                locale.language == "hu" -> PATTERN_12_HOUR_HUNGARIAN
                else -> PATTERN_12_HOUR
            },
            locale,
        )

    /** [minuteOfDay] is minutes since midnight, `0..1439`. */
    fun format(minuteOfDay: Int): String =
        format(LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR))

    fun format(time: LocalTime): String = formatter.format(time)
}

/** The composition's [TimeOfDayFormat], built from the device's 12/24-hour setting and [appLocale]. */
@Composable
fun rememberTimeOfDayFormat(): TimeOfDayFormat {
    val context = LocalContext.current
    val locale = appLocale()
    return remember(context, locale) {
        TimeOfDayFormat(
            is24Hour = DateFormat.is24HourFormat(context),
            locale = locale,
        )
    }
}
