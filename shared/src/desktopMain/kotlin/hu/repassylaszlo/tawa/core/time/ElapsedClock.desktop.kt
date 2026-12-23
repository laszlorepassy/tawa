package hu.repassylaszlo.tawa.core.time

// Of Java's clocks only this one is sure to count the time the PC sleeps.
@Suppress("ForbiddenMethodCall")
actual fun elapsedMillis(): Long = System.currentTimeMillis()
