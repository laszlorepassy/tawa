package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable

// Windows asks for no notification permission, so the notices that would use these are never shown.
@Composable
actual fun rememberNotificationPermissionRequest(onAnswered: () -> Unit): () -> Unit = {}

@Composable
actual fun rememberNotificationSettingsOpener(): () -> Unit = {}
