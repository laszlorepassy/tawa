package hu.repassylaszlo.tawa.sync

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.cio.CIO

internal actual val relayEngine: HttpClientEngineFactory<*> = CIO

internal actual val sendsWebSocketPings: Boolean = true
