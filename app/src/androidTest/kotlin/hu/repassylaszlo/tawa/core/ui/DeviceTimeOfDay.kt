package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.test.core.app.ApplicationProvider

/** Whether the device under test writes times as `21:05` or as `9:05 PM`. */
fun deviceUses24HourTime(): Boolean =
    DateFormat.is24HourFormat(ApplicationProvider.getApplicationContext<Context>())

/** The one of two literal expected strings that applies on this device. */
fun expectedTimeOnDevice(inTwentyFourHour: String, inTwelveHour: String): String =
    if (deviceUses24HourTime()) inTwentyFourHour else inTwelveHour

/** The notation the device is not using — for asserting a screen did not ignore the setting. */
fun unexpectedTimeOnDevice(inTwentyFourHour: String, inTwelveHour: String): String =
    if (deviceUses24HourTime()) inTwelveHour else inTwentyFourHour
