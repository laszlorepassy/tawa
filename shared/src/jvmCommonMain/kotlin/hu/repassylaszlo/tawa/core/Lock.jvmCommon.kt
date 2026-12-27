package hu.repassylaszlo.tawa.core

actual class Lock actual constructor() {
    private val monitor = Any()

    actual fun <T> withLock(block: () -> T): T = synchronized(monitor, block)
}
