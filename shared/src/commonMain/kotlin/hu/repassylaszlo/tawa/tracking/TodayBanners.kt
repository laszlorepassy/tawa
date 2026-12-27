package hu.repassylaszlo.tawa.tracking

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.component.Banner
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.rememberNotificationPermissionRequest
import hu.repassylaszlo.tawa.reminding.rememberNotificationSettingsOpener

/** The notices about missing permissions, or nothing; Windows asks for none, so it shows nothing. */
@Composable
fun TodayPermissionBanners(state: TodayUiState, onNotificationPermissionRequested: () -> Unit) {
    // First, because without this permission there is no reminder at all.
    if (state.notificationPermission.needsBanner()) {
        NotificationPermissionBanner(
            decision = state.notificationPermission,
            onPermissionRequested = onNotificationPermissionRequested,
        )
    }
    if (!state.canScheduleExactAlarms) {
        ExactAlarmBanner()
    }
}

/** There is something to do only in these two states. */
fun NotificationPermissionDecision.needsBanner(): Boolean =
    this == NotificationPermissionDecision.SHOULD_REQUEST || this == NotificationPermissionDecision.BLOCKED

@Composable
fun NotificationPermissionBanner(
    decision: NotificationPermissionDecision,
    onPermissionRequested: () -> Unit,
) {
    val blocked = decision == NotificationPermissionDecision.BLOCKED
    // The flag records that the dialog was shown, and the refresh reads the permission itself.
    val requestPermission = rememberNotificationPermissionRequest(onPermissionRequested)
    val openSettings = rememberNotificationSettingsOpener()
    val action = if (blocked) {
        Str.today_notification_permission_open_settings
    } else {
        Str.today_notification_permission_allow
    }
    Banner(stringResource(Str.today_notification_permission_banner), stringResource(action)) {
        if (blocked) openSettings() else requestPermission()
    }
}

/** Says that a sitting may end late, while Android does not let the app set exact alarms. */
@Composable
expect fun ExactAlarmNotice()

/** Only Android can lack the exact alarm permission; the others show nothing. */
@Composable
expect fun ExactAlarmBanner()
