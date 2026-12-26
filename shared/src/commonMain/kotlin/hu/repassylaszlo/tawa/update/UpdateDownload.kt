package hu.repassylaszlo.tawa.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val TIMEOUT_MINUTES = 9L
private const val BUFFER_BYTES = 64 * 1024

/** Keeps the downloaded file of one release in [folder], which is the updates' own. */
class UpdateDownload(private val folder: File) {
    private val client by lazy { OkHttpClient.Builder().callTimeout(TIMEOUT_MINUTES, TimeUnit.MINUTES).build() }

    /** The checksum is in its name, so that a file put on the release again under the same name is another one. */
    private fun place(file: ReleaseFile) = folder.resolve("${file.sha256}.${file.name.substringAfterLast('.')}")

    /** The file if it is here and whole. */
    fun find(file: ReleaseFile): File? = place(file).takeIf { it.isFile && it.sha256() == file.sha256 }

    /** Downloads [file] in place of any earlier one; `null` if that failed or it is not what the release promises. */
    suspend fun fetch(file: ReleaseFile): File? {
        clear()
        folder.mkdirs()
        val part = folder.resolve("download.part")
        if (!save(file.url, part) || part.sha256() != file.sha256) {
            part.delete()
            return null
        }
        return place(file).takeIf { part.renameTo(it) }
    }

    fun clear() {
        folder.listFiles()?.forEach { it.delete() }
    }

    private suspend fun save(url: String, target: File): Boolean = suspendCancellableCoroutine { waiting ->
        val call = client.newCall(Request.Builder().url(url).header("User-Agent", "Tawa").build())
        waiting.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resume(false)

                override fun onResponse(call: Call, response: Response) = waiting.resume(
                    try {
                        response.use { answer ->
                            if (answer.isSuccessful) {
                                target.outputStream().use { answer.body.byteStream().copyTo(it) }
                            }
                            answer.isSuccessful
                        }
                    } catch (_: IOException) {
                        false
                    },
                )
            },
        )
    }
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
