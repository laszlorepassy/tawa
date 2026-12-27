package hu.repassylaszlo.tawa.sync

/** Packs [bytes] as gzip. A suspend function, because a browser packs them in its own stream. */
internal expect suspend fun gzip(bytes: ByteArray): ByteArray

/** Unpacks gzip made by [gzip]; throws if it is damaged. */
internal expect suspend fun gunzip(bytes: ByteArray): ByteArray
