@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.core.ui.platform

import hu.repassylaszlo.tawa.portability.BackupFolder
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.OwnBackupFolder
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsString
import kotlin.js.Promise
import kotlinx.coroutines.await

/** Whether the browser can give the app a folder (File System Access: Chrome and Edge, not Safari or Firefox). */
fun browserCanPickFolder(): Boolean = js("typeof window.showDirectoryPicker === 'function'")

/**
 * The folders of the browser. A folder's address is the key of its handle in IndexedDB, as a handle cannot be written
 * as text; the handle is kept when the folder is picked, and the browser may ask again for the permission in a new
 * session, in which case the backup fails and says so. The copies before an import stay in [own].
 */
class BrowserBackupPlaces(override val own: OwnBackupFolder) : BackupPlaces {
    override fun open(address: String): BackupFolder = BrowserFolder(address)

    override suspend fun nameOf(address: String): String = folderName(address).await<JsString?>()?.toString() ?: address

    // The handle is kept since the folder was picked, within the click.
    override suspend fun keep(address: String) = Unit

    override suspend fun forget(address: String) {
        folderForget(address).await<JsAny?>()
    }
}

private class BrowserFolder(private val key: String) : BackupFolder {
    override suspend fun write(name: String, text: String): String? =
        folderWrite(key, name, text).await<JsString?>()?.toString()

    override suspend fun delete(id: String) {
        folderRemove(key, id).await<JsAny?>()
    }
}

/** The browser's folder dialog, which opens at once so that it stays within the click; gives the address, or `null`. */
internal fun folderPick(): Promise<JsString?> {
    installFolders()
    return js("window.tawaFolders.pick()")
}

private fun folderName(key: String): Promise<JsString?> {
    installFolders()
    return js("window.tawaFolders.name(key)")
}

private fun folderForget(key: String): Promise<JsAny?> {
    installFolders()
    return js("window.tawaFolders.forget(key)")
}

private fun folderWrite(key: String, file: String, text: String): Promise<JsString?> {
    installFolders()
    return js("window.tawaFolders.write(key, file, text)")
}

private fun folderRemove(key: String, file: String): Promise<JsAny?> {
    installFolders()
    return js("window.tawaFolders.remove(key, file)")
}

/** The helper of the folders, once per page: the handles in IndexedDB, and the calls that use them. */
private fun installFolders(): Unit = js(
    """void (window.tawaFolders ??= {
        open() {
            return this.db ??= new Promise((resolve, reject) => {
                const request = indexedDB.open('tawa-folders', 1);
                request.onupgradeneeded = () => request.result.createObjectStore('handles');
                request.onsuccess = () => resolve(request.result);
                request.onerror = () => reject(request.error);
            });
        },
        async store(mode, act) {
            const db = await this.open();
            return new Promise((resolve, reject) => {
                const tx = db.transaction('handles', mode);
                const request = act(tx.objectStore('handles'));
                tx.oncomplete = () => resolve(request.result);
                tx.onerror = () => reject(tx.error);
            });
        },
        async handle(key) {
            return (await this.store('readonly', (s) => s.get(key))) ?? null;
        },
        pick() {
            return window.showDirectoryPicker({ mode: 'readwrite' }).then(async (dir) => {
                const key = 'folder-' + Date.now();
                await this.store('readwrite', (s) => s.put(dir, key));
                return key;
            }, () => null);
        },
        name(key) {
            return this.handle(key).then((h) => (h ? h.name : null), () => null);
        },
        forget(key) {
            return this.store('readwrite', (s) => s.delete(key)).catch(() => {});
        },
        write(key, file, text) {
            return this.handle(key).then(async (h) => {
                if (!h || (await h.queryPermission({ mode: 'readwrite' })) !== 'granted') return null;
                const target = await h.getFileHandle(file, { create: true });
                const writable = await target.createWritable();
                await writable.write(text);
                await writable.close();
                return file;
            }).catch(() => null);
        },
        remove(key, file) {
            return this.handle(key).then((h) => (h ? h.removeEntry(file) : null)).catch(() => {});
        },
    })""",
)
