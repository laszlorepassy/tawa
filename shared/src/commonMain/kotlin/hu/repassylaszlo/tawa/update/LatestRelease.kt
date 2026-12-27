package hu.repassylaszlo.tawa.update

import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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

/** The release that GitHub's answer, a JSON text, describes; `null` if it is not one. */
internal fun parseRelease(json: String): Release? = try {
    val release = Json.parseToJsonElement(json).jsonObject
    release["name"]?.jsonPrimitive?.contentOrNull?.let { title ->
        val files = (release["assets"] as? JsonArray).orEmpty().mapNotNull(::fileIn)
        Release(title, release["body"]?.jsonPrimitive?.contentOrNull.orEmpty(), files)
    }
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
    } catch (_: IllegalArgumentException) {
        return null
    }
    return ReleaseFile(name, url, sha256, uploaded.toEpochMilliseconds())
}
