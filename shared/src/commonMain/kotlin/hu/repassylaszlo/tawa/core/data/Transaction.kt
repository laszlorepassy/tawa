package hu.repassylaszlo.tawa.core.data

/** Runs [block] as one change: all of it is written, or nothing. */
expect suspend fun <T> AppDatabase.inTransaction(block: suspend () -> T): T
