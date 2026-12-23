package hu.repassylaszlo.tawa.core.time

/**
 * Milliseconds on the clock sittings are timed by, which goes on while the device sleeps: Android's
 * `SystemClock.elapsedRealtime()`, which restarts with the phone, and the system time on a PC.
 */
expect fun elapsedMillis(): Long
