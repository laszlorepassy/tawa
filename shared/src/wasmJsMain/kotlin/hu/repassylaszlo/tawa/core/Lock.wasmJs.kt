package hu.repassylaszlo.tawa.core

// A browser page runs on one thread, so there is nothing to wait for.
actual class Lock actual constructor() {
    actual fun <T> withLock(block: () -> T): T = block()
}
