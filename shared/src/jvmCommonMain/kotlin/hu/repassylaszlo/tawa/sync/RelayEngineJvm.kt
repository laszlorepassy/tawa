package hu.repassylaszlo.tawa.sync

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import java.util.concurrent.TimeUnit

/**
 * OkHttp, as it tries the other addresses of the relay while one does not answer: a phone can be on a network where
 * IPv6 leads nowhere.
 */
internal actual fun relayClient(): HttpClient = HttpClient(OkHttp) {
    engine {
        config { pingInterval(PING_INTERVAL.inWholeSeconds, TimeUnit.SECONDS) }
    }
    install(WebSockets)
}

internal actual val sendsWebSocketPings: Boolean = true
