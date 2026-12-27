package hu.repassylaszlo.tawa.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.rememberNotificationPermissionRequest
import hu.repassylaszlo.tawa.reminding.rememberNotificationSettingsOpener

/** The notification permission on the second page, in each of its four states. */
@Composable
fun OnboardingPermissionAction(decision: NotificationPermissionDecision, onRequested: () -> Unit) {
    val requestPermission = rememberNotificationPermissionRequest(onRequested)
    // The system would refuse to show the dialog again, so this goes to its settings.
    val openSettings = rememberNotificationSettingsOpener()
    when (decision) {
        NotificationPermissionDecision.NOT_APPLICABLE -> Unit

        NotificationPermissionDecision.GRANTED -> Text(
            stringResource(Str.onboarding_permission_granted_body),
            style = onboardingBodyStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        NotificationPermissionDecision.SHOULD_REQUEST -> Column {
            Text(
                stringResource(Str.onboarding_permission_should_request_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(Str.onboarding_permission_should_request_action),
                onClick = requestPermission,
            )
        }

        NotificationPermissionDecision.BLOCKED -> Column {
            Text(
                stringResource(Str.onboarding_permission_blocked_body),
                style = onboardingBodyStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OnboardingAskButton(
                text = stringResource(Str.onboarding_permission_blocked_action),
                onClick = openSettings,
            )
        }
    }
}

/** The exact-alarm permission on the second page. It can be asked for any number of times, so it is on or off. */
@Composable
expect fun OnboardingExactAlarmAction(canSchedule: Boolean)

/** A permission ask inside the page: outlined, so that it does not compete with the forward button. */
@Composable
internal fun OnboardingAskButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.padding(top = Spacing.md).heightIn(min = Dimens.CompactIconButton),
    ) {
        Text(text)
    }
}
