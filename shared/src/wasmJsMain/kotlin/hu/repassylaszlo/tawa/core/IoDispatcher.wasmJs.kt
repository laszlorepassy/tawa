package hu.repassylaszlo.tawa.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

// A browser has no blocking IO threads; the default pool is the nearest thing, and the storage is async anyway.
actual val ioDispatcher: CoroutineDispatcher = Dispatchers.Default
