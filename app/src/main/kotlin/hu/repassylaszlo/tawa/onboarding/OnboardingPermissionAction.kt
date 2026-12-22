package hu.repassylaszlo.tawa.onboarding

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision

/** The notification permission on the second page, in each of its four states. */
@Composable
internal fun OnboardingPermissionAction(
    decision: NotificationPermissionDecision,
    onRequested: () -> Unit,
) {
    val context = LocalContext.current
    // The answer does not matter here: the flag records that the dialog was shown, and the caller reads the permission
    // itself again.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onRequested() }
    when (decision) {
        NotificationPermissionDecision.NOT_APPLICABLE -> Unit

        NotificationPermissionDecision.GRANTED -> Text(
            stringResource(R.string.onboarding_permission_granted_body),
            style = onboardingBodyStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        NotificationPermissionDecision.SHOULD_REQUEST -> Column {
            Text(
                stringResource(R.string.onboarding_permission_should_request_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(R.string.onboarding_permission_should_request_action),
                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            )
        }

        // The system would refuse to show the dialog again, so this goes to its settings.
        NotificationPermissionDecision.BLOCKED -> Column {
            Text(
                stringResource(R.string.onboarding_permission_blocked_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(R.string.onboarding_permission_blocked_action),
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                },
            )
        }
    }
}

/** The exact-alarm permission on the second page. It can be asked for any number of times, so it is on or off. */
@Composable
internal fun OnboardingExactAlarmAction(canSchedule: Boolean) {
    val context = LocalContext.current
    if (canSchedule) {
        Text(
            stringResource(R.string.onboarding_exact_alarm_granted_body),
            style = onboardingBodyStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column {
            Text(
                stringResource(R.string.onboarding_exact_alarm_denied_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(R.string.onboarding_exact_alarm_denied_action),
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            )
        }
    }
}

/** A permission ask inside the page: outlined, so that it does not compete with the forward button. */
@Composable
private fun OnboardingAskButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.padding(top = Spacing.md).heightIn(min = Dimens.CompactIconButton),
    ) {
        Text(text)
    }
}
