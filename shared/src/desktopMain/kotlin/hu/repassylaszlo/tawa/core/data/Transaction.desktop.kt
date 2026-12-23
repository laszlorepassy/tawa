package hu.repassylaszlo.tawa.core.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

actual suspend fun <T> AppDatabase.inTransaction(block: suspend () -> T): T =
    useWriterConnection { connection -> connection.immediateTransaction { block() } }
