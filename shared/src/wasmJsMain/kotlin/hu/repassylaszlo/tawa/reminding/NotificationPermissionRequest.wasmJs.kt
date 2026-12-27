package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable

// The browser's notification permission is not asked for yet (the notice states say "not applicable" on the web), so
// the notices that would use these are never shown.
@Composable
actual fun rememberNotificationPermissionRequest(onAnswered: () -> Unit): () -> Unit = {}

@Composable
actual fun rememberNotificationSettingsOpener(): () -> Unit = {}
