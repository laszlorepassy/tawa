// One for each thing the systems do in their own way.
@file:Suppress("TooManyFunctions")

package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.UIManager

/** The desktop app runs on Windows and on Linux. */
val isLinux: Boolean = System.getProperty("os.name") == "Linux"

val LocalBackHandlers = staticCompositionLocalOf { BackHandlers() }

/** Shows a message in the app's window; the window provides it. */
val LocalMessageBar = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val handlers = LocalBackHandlers.current
    val latest by rememberUpdatedState(onBack)
    if (!enabled) return
    DisposableEffect(handlers) {
        val handler = { latest() }
        handlers.add(handler)
        onDispose { handlers.remove(handler) }
    }
}

/** Nothing to do: the desktop app keeps the PC awake through the whole sitting, whichever screen is shown. */
@Composable
actual fun KeepScreenOn() = Unit

/** Nothing to do: on a keyboard Space and Enter press what is in focus. */
@Composable
actual fun VolumeButtons(onPress: () -> Unit) = Unit

actual val hasVolumeButtons = false

/** Java does not know the system's own setting, so the language decides. */
@Composable
actual fun is24HourClock(): Boolean = currentTexts().locale.language != Locale.ENGLISH.language

@Composable
actual fun appVersion(): String = System.getProperty("jpackage.app-version").orEmpty()

/** Java takes the fields only in this order; Android in any. */
private const val FIELD_ORDER = "yMEd"

actual fun localizedDateFormat(skeleton: String, locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofLocalizedPattern(skeleton.toList().sortedBy(FIELD_ORDER::indexOf).joinToString(""))
        .withLocale(locale)

@Composable
actual fun rememberMessageBar(): (String) -> Unit = LocalMessageBar.current

@Composable
actual fun rememberSavePicker(mimeType: String, onPicked: (PickedFile) -> Unit): (String) -> Unit =
    { name -> pickFile(FileDialog.SAVE, name, onPicked) }

@Composable
actual fun rememberOpenPicker(mimeType: String, onPicked: (PickedFile) -> Unit): () -> Unit =
    { pickFile(FileDialog.LOAD, if (mimeType == "application/json") "*.json" else "*.*", onPicked) }

/** The system's own dialog. It blocks, but goes on drawing the windows meanwhile. */
private fun pickFile(mode: Int, name: String, onPicked: (PickedFile) -> Unit) = EventQueue.invokeLater {
    val dialog = FileDialog(null as Frame?, "Tawa", mode)
    if (isLinux && mode == FileDialog.LOAD) {
        // There a pattern is not understood as a name, but this is, which Windows ignores.
        dialog.setFilenameFilter { _, file -> file.endsWith(name.removePrefix("*")) || name == "*.*" }
    } else {
        dialog.file = name
    }
    dialog.isVisible = true
    dialog.files.firstOrNull()?.let { onPicked(DiskFile(it)) }
}

@Composable
actual fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit = { pickFolder(onPicked) }

/** Java's own window, because its system dialog cannot pick a folder; on Windows it at least looks like one. */
private fun pickFolder(onPicked: (String) -> Unit) = EventQueue.invokeLater {
    val usualLook = UIManager.getLookAndFeel()
    if (!isLinux) UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    val chooser = JFileChooser()
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    val answer = chooser.showDialog(null, null)
    UIManager.setLookAndFeel(usualLook)
    if (answer == JFileChooser.APPROVE_OPTION) onPicked(chooser.selectedFile.path)
}

private class DiskFile(private val file: File) : PickedFile {
    override fun read(): String? = try {
        file.readText()
    } catch (_: IOException) {
        null
    }

    override fun write(text: String): Boolean = try {
        file.writeText(text)
        true
    } catch (_: IOException) {
        false
    }
}
