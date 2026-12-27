@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.InterProcessCoordinator
import androidx.datastore.core.ReadScope
import androidx.datastore.core.Storage
import androidx.datastore.core.StorageConnection
import androidx.datastore.core.WriteScope
import androidx.datastore.core.createSingleProcessCoordinator
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** The key of the settings in the browser's local storage. It is what the settings file is on the other platforms. */
private const val SETTINGS_KEY = "tawa.settings"

/**
 * The settings, as a DataStore of preferences. The keys and their names are the same as on the other platforms, so the
 * settings and backups made with them still apply. The browser has no file system for DataStore's own file, so the
 * preferences are kept as JSON in the local storage of the page's origin.
 */
fun browserPreferences(scope: CoroutineScope): DataStore<Preferences> =
    DataStoreFactory.create(storage = LocalStorageStorage(SETTINGS_KEY), scope = scope)

private class LocalStorageStorage(private val key: String) : Storage<Preferences> {
    override fun createConnection(): StorageConnection<Preferences> = LocalStorageConnection(key)
}

private class LocalStorageConnection(private val key: String) : StorageConnection<Preferences> {
    // One writer at a time, as DataStore expects. The page is one process, so the coordinator only works in it.
    private val writing = Mutex()

    override val coordinator: InterProcessCoordinator = createSingleProcessCoordinator(key)

    override suspend fun <R> readScope(block: suspend ReadScope<Preferences>.(locked: Boolean) -> R): R =
        Reader(key).block(false)

    override suspend fun writeScope(block: suspend WriteScope<Preferences>.() -> Unit) {
        writing.withLock { Writer(key).block() }
    }

    override fun close() = Unit
}

private class Reader(private val key: String) : ReadScope<Preferences> {
    override suspend fun readData(): Preferences = decode(storedText(key))

    override fun close() = Unit
}

private class Writer(private val key: String) : WriteScope<Preferences> {
    override suspend fun readData(): Preferences = decode(storedText(key))

    override suspend fun writeData(value: Preferences) = storeText(key, encode(value))

    override fun close() = Unit
}

// Each value is [type, value]: the type tells what its key is.
private fun encode(preferences: Preferences): String = JsonObject(
    preferences.asMap().entries.associate { (key, value) -> key.name to tagged(value) },
).toString()

private fun tagged(value: Any): JsonElement = when (value) {
    is String -> entry("s", JsonPrimitive(value))
    is Boolean -> entry("b", JsonPrimitive(value))
    is Int -> entry("i", JsonPrimitive(value))
    is Long -> entry("l", JsonPrimitive(value))
    is Float -> entry("f", JsonPrimitive(value))
    is Double -> entry("d", JsonPrimitive(value))
    is Set<*> -> entry("ss", JsonArray(value.map { JsonPrimitive(it.toString()) }))
    else -> error("A setting of ${value::class} cannot be stored in the browser")
}

private fun entry(type: String, value: JsonElement): JsonElement = JsonArray(listOf(JsonPrimitive(type), value))

private fun decode(text: String?): Preferences {
    if (text == null) return emptyPreferences()
    val pairs = Json.parseToJsonElement(text).jsonObject.map { (name, element) -> pairOf(name, element) }
    return mutablePreferencesOf(*pairs.toTypedArray()).toPreferences()
}

private fun pairOf(name: String, element: JsonElement): Preferences.Pair<*> {
    val entry = element.jsonArray
    val type = entry[0].jsonPrimitive.content
    val value = entry[1]
    return when (type) {
        "s" -> stringPreferencesKey(name) to value.jsonPrimitive.content
        "b" -> booleanPreferencesKey(name) to value.jsonPrimitive.boolean
        "i" -> intPreferencesKey(name) to value.jsonPrimitive.int
        "l" -> longPreferencesKey(name) to value.jsonPrimitive.long
        "f" -> floatPreferencesKey(name) to value.jsonPrimitive.float
        "d" -> doublePreferencesKey(name) to value.jsonPrimitive.double
        "ss" -> stringSetPreferencesKey(name) to value.jsonArray.map { it.jsonPrimitive.content }.toSet()
        else -> error("Unknown setting type $type")
    }
}

internal fun storedText(key: String): String? = js("localStorage.getItem(key)")

internal fun storeText(key: String, text: String): Unit = js("localStorage.setItem(key, text)")

internal fun removeText(key: String): Unit = js("localStorage.removeItem(key)")
