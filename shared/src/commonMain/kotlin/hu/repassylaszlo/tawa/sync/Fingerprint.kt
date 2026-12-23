package hu.repassylaszlo.tawa.sync

import java.security.MessageDigest

private val KEY_ORDER = compareBy<SyncItem>({ it.key.kind }, { it.key.practice }, { it.key.uid })

/** The same on two devices exactly when they know the same. */
fun SyncState.fingerprint(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    values.sortedWith(KEY_ORDER).forEach { item ->
        digest.update(SYNC_JSON.encodeToString(SyncItem.serializer(), item).toByteArray())
    }
    return digest.digest().toHex()
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
