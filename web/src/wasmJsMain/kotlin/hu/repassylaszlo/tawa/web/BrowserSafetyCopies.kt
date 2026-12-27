package hu.repassylaszlo.tawa.web

import hu.repassylaszlo.tawa.portability.OwnBackupFolder

/** The prefix of the copies in the local storage: each copy is one entry, named after its backup file. */
private const val COPY_PREFIX = "tawa.copy."

/**
 * The copies made before an import, kept in the browser's local storage, so that the import can be undone as on the
 * other platforms. The browser allows a few megabytes per page: a copy that does not fit is not written, and then the
 * import is not done either, which the import screen says.
 */
class LocalStorageOwnFolder : OwnBackupFolder {
    override fun names(): List<String> = storedKeys()
        .filter { it.startsWith(COPY_PREFIX) }
        .map { it.removePrefix(COPY_PREFIX) }
        .sorted()

    override fun read(name: String): String? = storedText(COPY_PREFIX + name)

    override suspend fun write(name: String, text: String): String? =
        if (storeTextIfRoom(COPY_PREFIX + name, text)) name else null

    override suspend fun delete(id: String) = removeText(COPY_PREFIX + id)
}

/** The keys of the local storage, which have no line break in them. */
private fun storedKeys(): List<String> {
    val joined = joinedStoredKeys()
    return if (joined.isEmpty()) emptyList() else joined.split('\n')
}

/** The keys joined with line breaks, as one expression for the JS call. */
private fun joinedStoredKeys(): String = js("Object.keys(localStorage).join('\\n')")

/** `false` when the browser has no room for the text, instead of an error. */
private fun storeTextIfRoom(key: String, text: String): Boolean =
    js("(() => { try { localStorage.setItem(key, text); return true; } catch (e) { return false; } })()")
