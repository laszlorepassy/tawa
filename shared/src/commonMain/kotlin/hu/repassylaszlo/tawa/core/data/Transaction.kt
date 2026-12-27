package hu.repassylaszlo.tawa.core.data

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection

/**
 * Runs [block] as one change: all of it is written, or nothing. The write lock is taken at the start, on every
 * platform, as the desktop app always did.
 */
suspend fun <T> AppDatabase.inTransaction(block: suspend () -> T): T =
    useWriterConnection { connection -> connection.immediateTransaction { block() } }
