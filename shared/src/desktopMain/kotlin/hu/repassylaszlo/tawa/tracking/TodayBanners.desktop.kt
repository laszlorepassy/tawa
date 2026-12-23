package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable

@Composable
actual fun TodayPermissionBanners(state: TodayUiState, onNotificationPermissionRequested: () -> Unit) = Unit

@Composable
actual fun ExactAlarmNotice() = Unit
