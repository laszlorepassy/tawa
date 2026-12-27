package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.notYetOnWeb
import kotlinx.coroutines.launch

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit): Unit = notYetOnWeb("BackHandler")

/** Keeps the screen on while it is composed, by the browser's wake lock; where there is none, nothing happens. */
@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        holdScreen()
        onDispose { releaseScreen() }
    }
}

/** The web app has no volume-button presses, so the volume buttons are left alone. */
@Composable
actual fun VolumeButtons(onPress: () -> Unit) = Unit

actual val hasVolumeButtons: Boolean = false

@Composable
actual fun is24HourClock(): Boolean = notYetOnWeb("is24HourClock")

@Composable
actual fun appVersion(): String = notYetOnWeb("appVersion")

@Composable
actual fun rememberMessageBar(): (String) -> Unit = LocalMessageBar.current

/** The share sheet where the browser has one, otherwise the text goes to the clipboard. */
@Composable
actual fun rememberTextSharing(title: String): (String) -> Unit = { text -> shareText(title, text) }

@Composable
actual fun rememberTextCopying(message: String): (String) -> Unit {
    val say = rememberMessageBar()
    val scope = rememberCoroutineScope()
    return { text -> scope.launch { if (copyText(text)) say(message) } }
}

/** A download: the browser saves the file where it decides, so the picker only gives the name. */
@Composable
actual fun rememberSavePicker(mimeType: String, onPicked: (PickedFile) -> Unit): (String) -> Unit {
    val latest by rememberUpdatedState(onPicked)
    return { name -> latest(DownloadFile(name, mimeType)) }
}

@Composable
actual fun rememberOpenPicker(mimeType: String, onPicked: (PickedFile) -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onPicked)
    val scope = rememberCoroutineScope()
    return {
        // The dialog opens here, within the click; the answer is waited for in the scope.
        val chosen = chooseFile(mimeType)
        scope.launch { awaitFile(chosen)?.let { latest(ChosenFile(it)) } }
    }
}

@Composable
actual fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onPicked)
    val scope = rememberCoroutineScope()
    return {
        val chosen = chooseFolder()
        scope.launch { awaitFolderName(chosen)?.let { latest(it) } }
    }
}
