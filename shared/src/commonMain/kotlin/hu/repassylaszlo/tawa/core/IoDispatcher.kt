package hu.repassylaszlo.tawa.core

import kotlinx.coroutines.CoroutineDispatcher

/** Where slow work, such as the disk, runs: the IO threads on the JVM, the background pool in the browser. */
expect val ioDispatcher: CoroutineDispatcher
