package hu.repassylaszlo.tawa.sync

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.js.Js

internal actual val relayEngine: HttpClientEngineFactory<*> = Js

// A browser cannot send a WebSocket ping; Relay sends a text message to keep the connection alive instead.
internal actual val sendsWebSocketPings: Boolean = false
