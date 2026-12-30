package hu.repassylaszlo.tawa.sync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.CloseReason
import io.ktor.websocket.DefaultWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Often enough for the routers on the way not to drop a silent connection. */
internal val PING_INTERVAL = 45.seconds
private val CLOSE_WAIT = 3.seconds

/**
 * Where the platform cannot send WebSocket pings (the browser cannot), the connection is kept alive with this text
 * message instead. The relay ignores every text message.
 */
private val KEEP_ALIVE_INTERVAL = 90.seconds
private const val KEEP_ALIVE_TEXT = "keep-alive"

/** What the relay itself says; the messages of the other devices are binary. */
private const val PEER_HERE = "here"
private const val PEER_GONE = "gone"
private const val STORED = "stored"

/** Before a message the relay is to keep for those that connect later. */
private const val KEEP = "keep"

/** What can happen while a device is connected. */
internal sealed interface SyncEvent {
    /** Another device has connected, or was there already. */
    data object PeerHere : SyncEvent

    /** No other device is connected. */
    data object PeerGone : SyncEvent
    /** The relay has kept what was last sent to be kept. */
    data object Stored : SyncEvent
    class Received(val sealed: ByteArray) : SyncEvent

    /** Something was written into the tables here. */
    data object LocalChange : SyncEvent
}

/**
 * The relay could not be reached, or, unless [isAtOpening], the connection to it broke. The sync waits, and tries again
 * later.
 */
internal class RelayFailure(
    cause: Throwable? = null,
    val isAtOpening: Boolean = false,
    /** What [SyncLog] says about it. */
    val detail: String = cause?.let(::describe).orEmpty(),
) : Exception("The connection to the relay failed", cause)

/** Where the relay runs. [url] is blank in a build made without one, which has no sync. */
data class RelayAddress(val url: String) {
    val isSet: Boolean get() = url.isNotBlank()
}

/** One connection to the relay. [events] fails with a [RelayFailure] when it breaks. */
internal class RelayConnection(
    val events: Channel<SyncEvent>,
    private val session: WebSocketSession,
    private val secret: SyncSecret,
) {
    /** `null` if it is not from one of the devices, or from a version of the app this one does not know. */
    suspend fun understand(received: SyncEvent.Received): SyncMessage? = try {
        secret.openMessage(received.sealed)
    } catch (_: UnreadableMessage) {
        null
    } catch (_: IllegalArgumentException) {
        // SerializationException is one of these.
        null
    }

    /** With [isKept] the relay keeps it too, in place of what it kept before. */
    @Suppress("TooGenericExceptionCaught") // Each platform fails with its own type.
    suspend fun send(message: SyncMessage, isKept: Boolean = false) {
        val frame = Frame.Binary(true, secret.seal(message))
        try {
            if (isKept) session.send(Frame.Text(KEEP))
            session.send(frame)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            throw RelayFailure(failure)
        }
    }
}

/** The client of the relay in the `relay` folder. */
class Relay(private val address: RelayAddress) {
    private val client by lazy { relayClient() }

    val isSet: Boolean get() = address.isSet

    /**
     * Runs [block] on a new connection of [device] to those with [secret], and closes it when that is done.
     * Throws [RelayFailure] if the relay cannot be reached.
     */
    @Suppress("TooGenericExceptionCaught") // Each platform fails with its own type.
    internal suspend fun <T> connect(secret: SyncSecret, device: String, block: suspend (RelayConnection) -> T): T =
        coroutineScope {
            val events = Channel<SyncEvent>(Channel.UNLIMITED)
            val url = "${address.url.trimEnd('/')}/room/${secret.room()}/$device"
            val session = try {
                client.webSocketSession(url)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                throw RelayFailure(failure, isAtOpening = true)
            }
            // Not stopped with the caller: what is sent just before closing is only sure to leave if the relay's
            // answer to the closing is waited for.
            val reader = launch(Job()) { read(session, events) }
            val keepAlive = if (sendsWebSocketPings) null else launch { keepAlive(session) }
            try {
                block(RelayConnection(events, session, secret))
            } finally {
                withContext(NonCancellable) {
                    keepAlive?.cancel()
                    // Sends what is still waiting first, and waits a little for the relay to answer.
                    try {
                        session.close(CloseReason(CloseReason.Codes.NORMAL, ""))
                    } catch (_: Exception) {
                        // Already closed: nothing to send.
                    }
                    withTimeoutOrNull(CLOSE_WAIT) { reader.join() }
                    reader.cancel()
                    session.cancel()
                }
            }
        }

    /** Sends a text message now and then, until the connection ends; a broken connection is the reader's to report. */
    private suspend fun keepAlive(session: WebSocketSession) {
        while (true) {
            delay(KEEP_ALIVE_INTERVAL)
            try {
                session.send(Frame.Text(KEEP_ALIVE_TEXT))
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                return
            }
        }
    }

    /** How the relay closed the connection, such as that it was too big a message. */
    private suspend fun closing(session: WebSocketSession): String {
        val reason = withTimeoutOrNull(CLOSE_WAIT) { (session as? DefaultWebSocketSession)?.closeReason?.await() }
        return reason?.let { "${it.code} ${it.message}".trim() }.orEmpty()
    }

    /** Passes what the relay sends on to [events], until the connection ends. */
    @Suppress("TooGenericExceptionCaught") // Each platform fails with its own type.
    private suspend fun read(session: WebSocketSession, events: Channel<SyncEvent>) {
        val ending = try {
            for (frame in session.incoming) pass(frame, events)
            RelayFailure(detail = closing(session))
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            RelayFailure(failure)
        }
        events.close(ending)
    }

    private fun pass(frame: Frame, events: Channel<SyncEvent>) {
        when (frame) {
            is Frame.Binary -> events.trySend(SyncEvent.Received(frame.data))
            is Frame.Text -> when (frame.data.decodeToString()) {
                PEER_HERE -> events.trySend(SyncEvent.PeerHere)
                PEER_GONE -> events.trySend(SyncEvent.PeerGone)
                STORED -> events.trySend(SyncEvent.Stored)
            }
            else -> Unit
        }
    }
}

/**
 * The client of the platform, with WebSockets: the browser has its own engine. It sends a ping every [PING_INTERVAL]
 * if [sendsWebSocketPings].
 */
internal expect fun relayClient(): HttpClient

/** `false` in the browser, which cannot send WebSocket pings: there the connection sends a text message instead. */
internal expect val sendsWebSocketPings: Boolean
