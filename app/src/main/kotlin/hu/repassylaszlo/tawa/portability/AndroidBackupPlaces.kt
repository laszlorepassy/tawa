package hu.repassylaszlo.tawa.portability

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject

private const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private const val BACKUP_MIME_TYPE = "application/json"

/** The address of the standard folder; a picked one is a `content:` address. */
private const val DOWNLOADS = "downloads"
private val DOWNLOADS_PATH = "${Environment.DIRECTORY_DOWNLOADS}/Tawa"

/** Folders of the system's picker, which may belong to any app, so any of them may refuse at any time. */
class AndroidBackupPlaces @Inject constructor(@ApplicationContext context: Context) : BackupPlaces {
    private val content = context.contentResolver

    override val own = DiskBackupFolder(context.filesDir.resolve("before-import"))

    /** In the Downloads, which needs no permission, and stays when the app is removed. */
    override val standard: String = DOWNLOADS

    override fun open(address: String): BackupFolder =
        if (address == DOWNLOADS) DownloadsFolder(content) else DocumentFolder(content, address.toUri())

    override suspend fun nameOf(address: String): String {
        if (address == DOWNLOADS) return DOWNLOADS_PATH
        val folder = address.toUri()
        val name = orNull {
            content.query(documentOf(folder), arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }
        return name ?: folder.lastPathSegment.orEmpty().substringAfterLast('/').substringAfterLast(':')
    }

    override suspend fun keep(address: String) {
        orNull { content.takePersistableUriPermission(address.toUri(), ACCESS) }
    }

    override suspend fun forget(address: String) {
        orNull { content.releasePersistableUriPermission(address.toUri(), ACCESS) }
    }
}

private class DocumentFolder(private val content: ContentResolver, private val folder: Uri) : BackupFolder {
    override suspend fun write(name: String, text: String): String? {
        val file = orNull { DocumentsContract.createDocument(content, documentOf(folder), BACKUP_MIME_TYPE, name) }
            ?: return null
        val written = orNull { content.openOutputStream(file, "wt")?.use { it.write(text.toByteArray()) } }
        if (written == null) delete(file.toString())
        return written?.let { file.toString() }
    }

    override suspend fun delete(id: String) {
        orNull { DocumentsContract.deleteDocument(content, id.toUri()) }
    }
}

private class DownloadsFolder(private val content: ContentResolver) : BackupFolder {
    override suspend fun write(name: String, text: String): String? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, BACKUP_MIME_TYPE)
            put(MediaStore.MediaColumns.RELATIVE_PATH, DOWNLOADS_PATH)
        }
        val file = orNull { content.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) } ?: return null
        val written = orNull { content.openOutputStream(file, "wt")?.use { it.write(text.toByteArray()) } }
        if (written == null) delete(file.toString())
        return written?.let { file.toString() }
    }

    override suspend fun delete(id: String) {
        orNull { content.delete(id.toUri(), null, null) }
    }
}

private fun documentOf(tree: Uri): Uri =
    DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

/** What the document providers are known to throw when the folder is gone or not allowed. */
private fun <T> orNull(ask: () -> T?): T? = try {
    ask()
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: IllegalStateException) {
    null
} catch (_: UnsupportedOperationException) {
    null
}
