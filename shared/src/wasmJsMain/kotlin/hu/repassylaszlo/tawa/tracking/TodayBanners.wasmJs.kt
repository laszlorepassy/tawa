package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable

// Only Android can lack the exact alarm permission, so nothing is shown here.
@Composable
actual fun ExactAlarmNotice() = Unit

@Composable
actual fun ExactAlarmBanner() = Unit
