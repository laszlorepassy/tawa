package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import hu.repassylaszlo.tawa.core.ui.platform.is24HourClock

/** The composition's [TimeOfDayFormat], built from the device's 12/24-hour setting and [appLocale]. */
@Composable
fun rememberTimeOfDayFormat(): TimeOfDayFormat {
    val is24Hour = is24HourClock()
    val locale = appLocale()
    return remember(is24Hour, locale) {
        TimeOfDayFormat(
            is24Hour = is24Hour,
            locale = locale,
        )
    }
}
