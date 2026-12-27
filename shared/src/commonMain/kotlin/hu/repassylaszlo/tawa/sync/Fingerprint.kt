package hu.repassylaszlo.tawa.sync

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.SHA256

private val KEY_ORDER = compareBy<SyncItem>({ it.key.kind }, { it.key.practice }, { it.key.uid })

private const val HEX_RADIX = 16
private const val BYTE_MASK = 0xff

/** The same on two devices exactly when they know the same. */
suspend fun SyncState.fingerprint(): String {
    val parts = values.sortedWith(KEY_ORDER).map {
        SYNC_JSON.encodeToString(SyncItem.serializer(), it).encodeToByteArray()
    }
    val all = ByteArray(parts.sumOf { it.size })
    var at = 0
    for (part in parts) {
        part.copyInto(all, at)
        at += part.size
    }
    return CryptographyProvider.Default.get(SHA256).hasher().hash(all).toHex()
}

internal fun ByteArray.toHex(): String =
    joinToString("") { (it.toInt() and BYTE_MASK).toString(HEX_RADIX).padStart(2, '0') }
