package hu.repassylaszlo.tawa.sync

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.websocket.WebSockets

internal actual fun relayClient(): HttpClient = HttpClient(Js) { install(WebSockets) }

// A browser cannot send a WebSocket ping; Relay sends a text message to keep the connection alive instead.
internal actual val sendsWebSocketPings: Boolean = false
