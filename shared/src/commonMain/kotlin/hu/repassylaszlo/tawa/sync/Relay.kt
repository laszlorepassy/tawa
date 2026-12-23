package hu.repassylaszlo.tawa.sync

import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString

/** Often enough for the routers on the way not to drop a silent connection. */
private const val PING_SECONDS = 45L
private const val CLOSE_NORMAL = 1000
private const val CLOSE_WAIT_MILLIS = 3_000L

/** What the relay itself says; the messages of the other devices are binary. */
private const val PEER_HERE = "here"
private const val PEER_GONE = "gone"

/** What can happen while a device is connected. */
internal sealed interface SyncEvent {
    /** Another device has connected, or was there already. */
    data object PeerHere : SyncEvent

    /** No other device is connected. */
    data object PeerGone : SyncEvent
    class Received(val sealed: ByteArray) : SyncEvent

    /** Something was written into the tables here. */
    data object LocalChange : SyncEvent
}

/** Where the relay runs. [url] is blank in a build made without one, which has no sync. */
data class RelayAddress(val url: String) {
    val isSet: Boolean get() = url.isNotBlank()
}

/** One connection to the relay. [events] fails with an [IOException] when it breaks. */
internal class RelayConnection(
    val events: Channel<SyncEvent>,
    private val socket: WebSocket,
    private val secret: SyncSecret,
) {
    /** `null` if it is not from one of the devices, or from a version of the app this one does not know. */
    fun understand(received: SyncEvent.Received): SyncMessage? = try {
        secret.openMessage(received.sealed)
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        // SerializationException is one of these.
        null
    }

    fun send(message: SyncMessage) {
        val isSent = socket.send(secret.seal(message).toByteString())
        if (!isSent) throw IOException("The connection to the relay is closed")
    }
}

/** The client of the relay in the `relay` folder. */
@Singleton
class Relay @Inject constructor(private val address: RelayAddress) {
    private val client by lazy { OkHttpClient.Builder().pingInterval(PING_SECONDS, TimeUnit.SECONDS).build() }

    val isSet: Boolean get() = address.isSet

    /** Runs [block] on a new connection of [device] to those with [secret], and closes it when that is done. */
    internal suspend fun <T> connect(secret: SyncSecret, device: String, block: suspend (RelayConnection) -> T): T {
        val events = Channel<SyncEvent>(Channel.UNLIMITED)
        val closed = CompletableDeferred<Unit>()
        val request = Request.Builder().url("${address.url.trimEnd('/')}/room/${secret.room}/$device").build()
        val socket = client.newWebSocket(request, Listener(events, closed))
        try {
            return block(RelayConnection(events, socket, secret))
        } finally {
            // Sends what is still waiting first.
            socket.close(CLOSE_NORMAL, null)
            withContext(NonCancellable) { withTimeoutOrNull(CLOSE_WAIT_MILLIS) { closed.await() } }
            socket.cancel()
        }
    }
}

private class Listener(
    private val events: Channel<SyncEvent>,
    private val closed: CompletableDeferred<Unit>,
) : WebSocketListener() {
    override fun onMessage(webSocket: WebSocket, text: String) {
        when (text) {
            PEER_HERE -> events.trySend(SyncEvent.PeerHere)
            PEER_GONE -> events.trySend(SyncEvent.PeerGone)
        }
    }

    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        events.trySend(SyncEvent.Received(bytes.toByteArray()))
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        webSocket.close(CLOSE_NORMAL, null)
        end(IOException("The relay closed the connection: $code"))
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = end(IOException("Closed: $code"))

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = end(IOException(t))

    private fun end(cause: IOException) {
        events.close(cause)
        closed.complete(Unit)
    }
}
