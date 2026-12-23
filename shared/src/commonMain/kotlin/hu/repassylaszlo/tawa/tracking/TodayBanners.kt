package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable

/** The notices about missing permissions, or nothing; Windows asks for none. */
@Composable
expect fun TodayPermissionBanners(state: TodayUiState, onNotificationPermissionRequested: () -> Unit)

/** Says that a sitting may end late, while Android does not let the app set exact alarms. */
@Composable
expect fun ExactAlarmNotice()
