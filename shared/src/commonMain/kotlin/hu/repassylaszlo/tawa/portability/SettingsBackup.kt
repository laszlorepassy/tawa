package hu.repassylaszlo.tawa.portability

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Settings by the type of what is stored: a key does not tell it. */
class SettingKeys(
    val switches: List<Preferences.Key<Boolean>> = emptyList(),
    val numbers: List<Preferences.Key<Int>> = emptyList(),
    val texts: List<Preferences.Key<String>> = emptyList(),
) {
    operator fun plus(other: SettingKeys) =
        SettingKeys(switches + other.switches, numbers + other.numbers, texts + other.texts)
}

/**
 * Carries the owner's choices, the [keys], to and from [BackupFile.settings]. The rest of the store is about this
 * device: its pairing, its backup folder, what it has already asked.
 */
class SettingsBackup(private val dataStore: DataStore<Preferences>, private val keys: SettingKeys) {
    /** A setting never touched is there as `null`, so that restoring the backup brings its default back. */
    suspend fun read(): Map<String, JsonElement> {
        val stored = dataStore.data.first()
        return keys.switches.associate { it.name to JsonPrimitive(stored[it]) } +
            keys.numbers.associate { it.name to JsonPrimitive(stored[it]) } +
            keys.texts.associate { it.name to JsonPrimitive(stored[it]) }
    }

    /** What [saved] does not have, or has in a form unknown here, stays as it is. */
    suspend fun restore(saved: Map<String, JsonElement>) {
        dataStore.edit { stored ->
            keys.switches.forEach { key -> stored.restore(key, saved) { it.booleanOrNull } }
            keys.numbers.forEach { key -> stored.restore(key, saved) { it.intOrNull } }
            keys.texts.forEach { key ->
                stored.restore(key, saved) { text -> text.contentOrNull.takeIf { text.isString } }
            }
        }
    }

    private fun <T> MutablePreferences.restore(
        key: Preferences.Key<T>,
        saved: Map<String, JsonElement>,
        parse: (JsonPrimitive) -> T?,
    ) {
        val value = saved[key.name] as? JsonPrimitive ?: return
        if (value is JsonNull) remove(key) else parse(value)?.let { this[key] = it }
    }
}
