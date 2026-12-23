package hu.repassylaszlo.tawa.tracking

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import hu.repassylaszlo.tawa.core.ui.component.Banner
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision


@Composable
actual fun TodayPermissionBanners(state: TodayUiState, onNotificationPermissionRequested: () -> Unit) {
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
    val context = LocalContext.current
    val blocked = decision == NotificationPermissionDecision.BLOCKED
    // The answer does not matter here: the flag records that the dialog was shown, and the refresh reads the permission
    // itself.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onPermissionRequested() }
    val action = if (blocked) {
        Str.today_notification_permission_open_settings
    } else {
        Str.today_notification_permission_allow
    }
    Banner(stringResource(Str.today_notification_permission_banner), stringResource(action)) {
        if (blocked) {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        } else {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Read again whenever the screen comes back, as from the system's settings. */
@Composable
actual fun ExactAlarmNotice() {
    val alarms = LocalContext.current.getSystemService(AlarmManager::class.java)
    var allowed by remember { mutableStateOf(alarms.canScheduleExactAlarms()) }
    LifecycleResumeEffect(alarms) {
        allowed = alarms.canScheduleExactAlarms()
        onPauseOrDispose {}
    }
    if (!allowed) ExactAlarmBanner()
}

@Composable
fun ExactAlarmBanner() {
    val context = LocalContext.current
    Banner(
        stringResource(Str.today_exact_alarm_banner),
        stringResource(Str.today_exact_alarm_banner_action),
    ) {
        val uri = Uri.parse("package:${context.packageName}")
        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
    }
}
