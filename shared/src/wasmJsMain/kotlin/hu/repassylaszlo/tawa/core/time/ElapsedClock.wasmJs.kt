package hu.repassylaszlo.tawa.core.time

import kotlin.time.Clock

// As on the desktop: the wall clock goes on while the device sleeps.
@Suppress("ForbiddenMethodCall")
actual fun elapsedMillis(): Long = Clock.System.now().toEpochMilliseconds()
