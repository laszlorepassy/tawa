package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.notYetOnWeb

@Composable
actual fun rememberNotificationPermissionRequest(onAnswered: () -> Unit): () -> Unit =
    notYetOnWeb("rememberNotificationPermissionRequest")

@Composable
actual fun rememberNotificationSettingsOpener(): () -> Unit = notYetOnWeb("rememberNotificationSettingsOpener")
