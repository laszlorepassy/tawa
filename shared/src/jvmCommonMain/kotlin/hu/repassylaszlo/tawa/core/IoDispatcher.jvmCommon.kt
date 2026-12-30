package hu.repassylaszlo.tawa.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@Suppress("InjectDispatcher") // This is the one that is handed out.
actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
