// One for each thing the systems do in their own way.
@file:Suppress("TooManyFunctions")

package hu.repassylaszlo.tawa.core.ui.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import java.io.IOException
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
actual fun VolumeButtons(onPress: () -> Unit) {
    val keys = (LocalActivity.current as? VolumeKeysOwner)?.volumeKeys ?: return
    val latest by rememberUpdatedState(onPress)
    DisposableEffect(keys) {
        val listener = { latest() }
        keys.listen(listener)
        onDispose { keys.stop(listener) }
    }
}

@Composable
actual fun is24HourClock(): Boolean {
    val context = LocalContext.current
    return remember(context) { DateFormat.is24HourFormat(context) }
}

@Composable
actual fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
}

actual fun localizedDateFormat(skeleton: String, locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

@Composable
actual fun rememberMessageBar(): (String) -> Unit {
    val context = LocalContext.current
    return { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
}

@Composable
actual fun rememberTextSharing(title: String): (String) -> Unit {
    val context = LocalContext.current
    return { text ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, title))
    }
}

@Composable
actual fun rememberTextCopying(message: String): (String) -> Unit {
    val context = LocalContext.current
    val say = rememberMessageBar()
    return { text ->
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(message)
    }
}

@Composable
actual fun rememberSavePicker(mimeType: String, onPicked: (PickedFile) -> Unit): (String) -> Unit {
    val content = LocalContext.current.contentResolver
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        uri?.let { onPicked(ContentFile(content, it)) }
    }
    return { launcher.launch(it) }
}

@Composable
actual fun rememberOpenPicker(mimeType: String, onPicked: (PickedFile) -> Unit): () -> Unit {
    val content = LocalContext.current.contentResolver
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onPicked(ContentFile(content, it)) }
    }
    return { launcher.launch(arrayOf(mimeType)) }
}

@Composable
actual fun rememberFolderPicker(onPicked: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { onPicked(it.toString()) }
    }
    return { launcher.launch(null) }
}

/** A document provider may refuse with either exception, long after the file was picked. */
private class ContentFile(private val content: ContentResolver, private val uri: Uri) : PickedFile {
    override fun read(): String? = try {
        content.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** `"wt"`: overwriting a longer file must not leave its end behind. */
    override fun write(text: String): Boolean = try {
        content.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

actual val hasVolumeButtons = true
