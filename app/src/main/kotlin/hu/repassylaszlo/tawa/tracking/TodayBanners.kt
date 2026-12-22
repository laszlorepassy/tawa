package hu.repassylaszlo.tawa.tracking

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision


/** The notices about missing permissions, or nothing. */
@Composable
internal fun TodayPermissionBanners(state: TodayUiState, onNotificationPermissionRequested: () -> Unit) {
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
internal fun NotificationPermissionDecision.needsBanner(): Boolean =
    this == NotificationPermissionDecision.SHOULD_REQUEST || this == NotificationPermissionDecision.BLOCKED

@Composable
internal fun NotificationPermissionBanner(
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
        R.string.today_notification_permission_open_settings
    } else {
        R.string.today_notification_permission_allow
    }
    Banner(stringResource(R.string.today_notification_permission_banner), stringResource(action)) {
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

@Composable
internal fun ExactAlarmBanner() {
    val context = LocalContext.current
    Banner(
        stringResource(R.string.today_exact_alarm_banner),
        stringResource(R.string.today_exact_alarm_banner_action),
    ) {
        val uri = Uri.parse("package:${context.packageName}")
        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
    }
}

/**
 * One notice. The button is on a line of its own: beside it, a narrow phone or large text would leave the message only
 * a few letters of width.
 */
@Composable
private fun Banner(message: String, action: String, onAction: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
    ) {
        Column(Modifier.padding(start = Spacing.lg, top = Spacing.lg, end = Spacing.sm, bottom = Spacing.xs)) {
            Text(
                message,
                modifier = Modifier.padding(end = Spacing.sm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(action) }
        }
    }
}
