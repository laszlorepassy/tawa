@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.datastore.core.DataStore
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
 * settings and backups made with them still apply.
 *
 * DataStore's own storage needs a file, and the browser has none here; and `DataStoreFactory.create` with a custom
 * storage is not implemented on wasm (it throws at once). So this is a small DataStore of its own: the preferences are
 * kept in memory, read from and written as JSON to the local storage of the page's origin, one write at a time.
 */
fun browserPreferences(): DataStore<Preferences> = LocalStorageDataStore(SETTINGS_KEY)

private class LocalStorageDataStore(private val key: String) : DataStore<Preferences> {
    private val current = MutableStateFlow(readStored(key))

    // One writer at a time, as DataStore expects. The page is one process, and the Web Lock keeps it one tab.
    private val writing = Mutex()

    override val data: StateFlow<Preferences> get() = current

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        writing.withLock {
            val before = current.value
            val after = transform(before)
            if (after == before) return@withLock after
            // Where the browser has no room, the change does not happen: the settings stay as they were, and no error
            // is thrown into the screen that changed them.
            if (!storeTextIfRoom(key, encode(after))) return@withLock before
            current.value = after
            after
        }
}

/** `false` when the browser has no room for the text, instead of an error. */
internal fun storeTextIfRoom(key: String, text: String): Boolean =
    js("(() => { try { localStorage.setItem(key, text); return true; } catch (e) { return false; } })()")

/** The stored settings; a missing or unreadable value gives empty settings, as a new DataStore does. */
private fun readStored(key: String): Preferences =
    try {
        decode(storedText(key))
    } catch (e: IllegalArgumentException) {
        emptyPreferences()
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
