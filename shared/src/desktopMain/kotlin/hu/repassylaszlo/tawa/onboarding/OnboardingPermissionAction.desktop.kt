package hu.repassylaszlo.tawa.onboarding

import androidx.compose.runtime.Composable

// Windows asks for no exact alarm permission, so the page with these is never shown.
@Composable
actual fun OnboardingExactAlarmAction(canSchedule: Boolean) = Unit
