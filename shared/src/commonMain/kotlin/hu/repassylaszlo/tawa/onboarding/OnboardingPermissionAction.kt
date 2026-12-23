package hu.repassylaszlo.tawa.onboarding

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision

/** The notification permission on the second page, in each of its four states. */
@Composable
expect fun OnboardingPermissionAction(decision: NotificationPermissionDecision, onRequested: () -> Unit)

/** The exact-alarm permission on the second page. It can be asked for any number of times, so it is on or off. */
@Composable
expect fun OnboardingExactAlarmAction(canSchedule: Boolean)
