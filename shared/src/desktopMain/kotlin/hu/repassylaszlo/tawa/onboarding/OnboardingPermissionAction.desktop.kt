package hu.repassylaszlo.tawa.onboarding

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision

// Windows asks for no permission, so the page with these is never shown.
@Composable
actual fun OnboardingPermissionAction(decision: NotificationPermissionDecision, onRequested: () -> Unit) = Unit

@Composable
actual fun OnboardingExactAlarmAction(canSchedule: Boolean) = Unit
