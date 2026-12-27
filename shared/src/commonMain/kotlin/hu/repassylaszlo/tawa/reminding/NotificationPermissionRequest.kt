package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable

/**
 * What the platform gives the shared notice and onboarding UI to ask for the notification permission: the request
 * returned here shows the system's dialog. [onAnswered] runs after the answer; the caller reads the permission again
 * itself, so the answer does not matter here.
 */
@Composable
expect fun rememberNotificationPermissionRequest(onAnswered: () -> Unit): () -> Unit

/** Opens the system's notification settings of the app, where a refused permission is changed. */
@Composable
expect fun rememberNotificationSettingsOpener(): () -> Unit
