package hu.repassylaszlo.tawa.sync

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.js.Js

internal actual val relayEngine: HttpClientEngineFactory<*> = Js
