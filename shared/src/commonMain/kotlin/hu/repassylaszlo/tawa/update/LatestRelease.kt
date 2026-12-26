package hu.repassylaszlo.tawa.update

import java.io.IOException
import java.time.DateTimeException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val LATEST_RELEASE_URL = "https://api.github.com/repos/laszlorepassy/tawa/releases/latest"
private const val TIMEOUT_SECONDS = 20L

/** What the app reads of a release. */
data class Release(val title: String, val notes: String = "", val files: List<ReleaseFile> = emptyList())

/** A file of a release, as GitHub describes it. [sha256] is in hexadecimal, [uploaded] in milliseconds. */
@Serializable
data class ReleaseFile(val name: String, val url: String, val sha256: String, val uploaded: Long)

/** Where the app hears of new versions. */
fun interface LatestRelease {
    /** `null` if it could not be read, for whatever reason. */
    suspend fun read(): Release?
}

/** Asks GitHub. The request says nothing about the device, its user or the installed version. */
class GitHubRelease(private val url: String = LATEST_RELEASE_URL) : LatestRelease {
    private val client by lazy { OkHttpClient.Builder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build() }

    override suspend fun read(): Release? = suspendCancellableCoroutine { waiting ->
        // GitHub refuses a request without a User-Agent.
        val request = Request.Builder().url(url)
            .header("User-Agent", "Tawa")
            .header("Accept", "application/vnd.github+json")
            .build()
        val call = client.newCall(request)
        waiting.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resume(null)

                override fun onResponse(call: Call, response: Response) = waiting.resume(response.use(::releaseIn))
            },
        )
    }
}

private fun releaseIn(response: Response): Release? = try {
    if (response.isSuccessful) {
        val release = Json.parseToJsonElement(response.body.string()).jsonObject
        release["name"]?.jsonPrimitive?.contentOrNull?.let { title ->
            val files = (release["assets"] as? JsonArray).orEmpty().mapNotNull(::fileIn)
            Release(title, release["body"]?.jsonPrimitive?.contentOrNull.orEmpty(), files)
        }
    } else {
        null
    }
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    // Not the expected JSON; SerializationException is one of these.
    null
}

private const val SHA256 = "sha256:"

/** `null` if anything is missing: a file that cannot be checked is not one to install. */
@Suppress("ReturnCount")
private fun fileIn(asset: JsonElement): ReleaseFile? {
    fun text(key: String) = asset.jsonObject[key]?.jsonPrimitive?.contentOrNull
    val name = text("name") ?: return null
    val url = text("browser_download_url") ?: return null
    val sha256 = text("digest")?.takeIf { it.startsWith(SHA256) }?.removePrefix(SHA256) ?: return null
    val uploaded = try {
        Instant.parse(text("updated_at").orEmpty())
    } catch (_: DateTimeException) {
        return null
    }
    return ReleaseFile(name, url, sha256, uploaded.toEpochMilli())
}
