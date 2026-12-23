package hu.repassylaszlo.tawa.core.data

import androidx.room.withTransaction

actual suspend fun <T> AppDatabase.inTransaction(block: suspend () -> T): T = withTransaction(block)
