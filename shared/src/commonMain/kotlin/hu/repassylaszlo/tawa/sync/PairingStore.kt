package hu.repassylaszlo.tawa.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val CODE = stringPreferencesKey("sync_code")
private val DEVICE = stringPreferencesKey("sync_device")
private val CONFIRMED = booleanPreferencesKey("sync_confirmed")

/**
 * The devices this one is in sync with, known by the secret they share. Not [isConfirmed] while the [code] only waits
 * for the first of them. [device] is the name of this one among them, new each time it joins.
 */
data class Pairing(val code: String, val isConfirmed: Boolean, val device: String = newDeviceName())

internal fun newDeviceName(): String = UUID.randomUUID().toString().replace("-", "")

/** Remembers whom this device is in sync with. */
class PairingStore @Inject constructor(private val dataStore: DataStore<Preferences>) {
    val pairing: Flow<Pairing?> = dataStore.data
        .map { stored ->
            val device = stored[DEVICE]
            stored[CODE]?.takeIf { device != null }?.let { Pairing(it, stored[CONFIRMED] ?: false, device.orEmpty()) }
        }
        .distinctUntilChanged()

    suspend fun save(pairing: Pairing) {
        dataStore.edit {
            it[CODE] = pairing.code
            it[DEVICE] = pairing.device
            it[CONFIRMED] = pairing.isConfirmed
        }
    }

    suspend fun clear() {
        dataStore.edit {
            it -= CODE
            it -= DEVICE
            it -= CONFIRMED
        }
    }

    /** Forgets a code nobody used. */
    suspend fun dropUnconfirmed() {
        if (pairing.first()?.isConfirmed == false) clear()
    }
}
