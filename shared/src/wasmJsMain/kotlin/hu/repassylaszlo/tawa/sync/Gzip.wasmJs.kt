package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.notYetOnWeb

// To use the browser CompressionStream("gzip"); not written yet (step 3c, needed for sync in step 5).
internal actual suspend fun gzip(bytes: ByteArray): ByteArray = notYetOnWeb("gzip (CompressionStream)")

internal actual suspend fun gunzip(bytes: ByteArray): ByteArray = notYetOnWeb("gunzip (DecompressionStream)")
