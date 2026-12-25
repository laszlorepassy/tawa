// One for each thing the systems do in their own way.
@file:Suppress("TooManyFunctions")

package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Takes the system's Back: the gesture on a phone, Esc on a PC. The one composed last goes first. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** Keeps the screen on as long as it is composed. */
@Composable
expect fun KeepScreenOn()

/** As long as it is composed, the volume buttons of a phone call [onPress] and leave the volume alone. */
@Composable
expect fun VolumeButtons(onPress: () -> Unit)

/** Whether [VolumeButtons] ever notices a press. */
expect val hasVolumeButtons: Boolean

/** The device's own 12/24-hour setting. */
@Composable
expect fun is24HourClock(): Boolean

/** The version of the installed app; empty when it runs from the source. */
@Composable
expect fun appVersion(): String

/** The date format of [locale] with the fields of [skeleton], such as `MMMMd`, in the order the language has them. */
expect fun localizedDateFormat(skeleton: String, locale: Locale): DateTimeFormatter

/** Shows a short message that goes away by itself. */
@Composable
expect fun rememberMessageBar(): (String) -> Unit

/** Hands a text over to another app, under [title]: the share sheet on a phone, the clipboard on a PC. */
@Composable
expect fun rememberTextSharing(title: String): (String) -> Unit

/** Puts a text on the clipboard, and says [message] unless the system itself shows that it was copied. */
@Composable
expect fun rememberTextCopying(message: String): (String) -> Unit

/** A file the user picked. */
interface PickedFile {
    /** `null` if it cannot be read. */
    fun read(): String?

    /** Replaces what is in it; `false` if that failed. */
    fun write(text: String): Boolean
}

/** The system's "save as" dialog; the returned function opens it with a file name. */
@Composable
expect fun rememberSavePicker(mimeType: String, onPicked: (PickedFile) -> Unit): (String) -> Unit

/** The system's "open" dialog. */
@Composable
expect fun rememberOpenPicker(mimeType: String, onPicked: (PickedFile) -> Unit): () -> Unit

/** The system's folder picker; it gives the address of the folder, for `BackupPlaces`. */
@Composable
expect fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit
