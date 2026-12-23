package hu.repassylaszlo.tawa.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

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
