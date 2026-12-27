package hu.repassylaszlo.tawa.update

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val LATEST_RELEASE_URL = "https://api.github.com/repos/laszlorepassy/tawa/releases/latest"
private const val TIMEOUT_SECONDS = 20L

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

/** `null` if the answer is not a success, or cannot be read. */
private fun releaseIn(response: Response): Release? = try {
    if (response.isSuccessful) parseRelease(response.body.string()) else null
} catch (_: IOException) {
    null
}
