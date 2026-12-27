package hu.repassylaszlo.tawa.core

/**
 * Keeps threads from working on the same value at once, for the few places that share one. A platform
 * provides the lock, so that the common code needs no Java for it. It is reentrant.
 */
expect class Lock() {
    fun <T> withLock(block: () -> T): T
}
