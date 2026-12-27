@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.core.ui.platform

import hu.repassylaszlo.tawa.portability.BACKUP_JSON_MIME_TYPE
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsBoolean
import kotlin.js.JsString
import kotlin.js.Promise
import kotlin.js.toBoolean
import kotlinx.coroutines.await

/** The download of a text: the browser saves it under [name], where it decides. */
internal class DownloadFile(private val name: String, private val mimeType: String) : PickedFile {
    // A download cannot be read back.
    override suspend fun read(): String? = null

    override suspend fun write(text: String): Boolean {
        val saved = saveTextFile(name, mimeType, text)
        // The web's backup reminder counts from the last backup; the download is the only trace of one in the browser.
        if (saved && mimeType == BACKUP_JSON_MIME_TYPE) noteBackupSaved(LAST_BACKUP_KEY)
        return saved
    }
}

/** The local storage key of the time (epoch milliseconds) the last backup file was downloaded. */
const val LAST_BACKUP_KEY = "tawa.last-backup"

private fun noteBackupSaved(key: String): Unit = js("localStorage.setItem(key, String(Date.now()))")

/** A file the user chose with the browser's own dialog. It can be read, but not written back. */
internal class ChosenFile(private val file: JsAny) : PickedFile {
    override suspend fun read(): String? = try {
        readText(file).await<JsString?>()?.toString()
    } catch (_: Throwable) {
        null
    }

    override suspend fun write(text: String): Boolean = false
}

/** Whether the text is on the clipboard; `false` where the browser does not let the page write there. */
internal suspend fun copyText(text: String): Boolean = copyToClipboard(text).await<JsBoolean>().toBoolean()

/** Hands the text to the system's share sheet; where there is none, it is copied instead. */
internal fun shareText(title: String, text: String): Unit = shareOrCopy(title, text)

/** The file the user chose; `null` if none was. */
internal suspend fun awaitFile(chosen: Promise<JsAny?>): JsAny? = chosen.await<JsAny?>()

/** The name of the folder the user chose; `null` if none was. */
internal suspend fun awaitFolderName(chosen: Promise<JsString?>): String? = chosen.await<JsString?>()?.toString()

/** The browser's file dialog. It opens at once, so that it stays within the click that asked for it. */
internal fun chooseFile(accept: String): Promise<JsAny?> = pickFile(accept)

/** The browser's folder dialog, where there is one; it gives the name of the folder, or `null`. */
internal fun chooseFolder(): Promise<JsString?> = pickFolder()

private fun saveTextFile(name: String, mimeType: String, text: String): Boolean = js(
    """(() => {
        try {
            const url = URL.createObjectURL(new Blob([text], { type: mimeType }));
            const link = document.createElement('a');
            link.href = url;
            link.download = name;
            document.body.appendChild(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 60000);
            return true;
        } catch (e) {
            return false;
        }
    })()""",
)

private fun readText(file: JsAny): Promise<JsString?> = js("file.text()")

private fun copyToClipboard(text: String): Promise<JsBoolean> = js(
    """(() => navigator.clipboard
        ? navigator.clipboard.writeText(text).then(() => true, () => false)
        : Promise.resolve(false))()""",
)

private fun shareOrCopy(title: String, text: String): Unit = js(
    """(() => {
        if (navigator.share) {
            navigator.share({ title: title, text: text }).catch(() => {});
        } else if (navigator.clipboard) {
            navigator.clipboard.writeText(text).catch(() => {});
        }
    })()""",
)

private fun pickFile(accept: String): Promise<JsAny?> = js(
    """new Promise(resolve => {
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = accept;
        input.style.display = 'none';
        document.body.appendChild(input);
        const done = (file) => { input.remove(); resolve(file); };
        input.addEventListener('change', () => done(input.files && input.files[0] ? input.files[0] : null));
        input.addEventListener('cancel', () => done(null));
        input.click();
    })""",
)

private fun pickFolder(): Promise<JsString?> = js(
    """(window.showDirectoryPicker
        ? window.showDirectoryPicker().then(folder => folder.name, () => null)
        : Promise.resolve(null))""",
)
