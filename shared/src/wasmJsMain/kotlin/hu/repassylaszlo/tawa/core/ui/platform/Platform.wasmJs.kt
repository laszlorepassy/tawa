package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.notYetOnWeb

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit): Unit = notYetOnWeb("BackHandler")

// Not written yet: the web keeps the screen on while a sitting runs (step 3).
@Composable
actual fun KeepScreenOn(): Unit = notYetOnWeb("KeepScreenOn")

/** The web app has no volume-button presses, so the volume buttons are left alone. */
@Composable
actual fun VolumeButtons(onPress: () -> Unit) = Unit

actual val hasVolumeButtons: Boolean = false

@Composable
actual fun is24HourClock(): Boolean = notYetOnWeb("is24HourClock")

@Composable
actual fun appVersion(): String = notYetOnWeb("appVersion")

@Composable
actual fun rememberMessageBar(): (String) -> Unit = notYetOnWeb("rememberMessageBar")

@Composable
actual fun rememberTextSharing(title: String): (String) -> Unit = notYetOnWeb("rememberTextSharing")

@Composable
actual fun rememberTextCopying(message: String): (String) -> Unit = notYetOnWeb("rememberTextCopying")

@Composable
actual fun rememberSavePicker(mimeType: String, onPicked: (PickedFile) -> Unit): (String) -> Unit =
    notYetOnWeb("rememberSavePicker")

@Composable
actual fun rememberOpenPicker(mimeType: String, onPicked: (PickedFile) -> Unit): () -> Unit =
    notYetOnWeb("rememberOpenPicker")

@Composable
actual fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit = notYetOnWeb("rememberFolderPicker")
