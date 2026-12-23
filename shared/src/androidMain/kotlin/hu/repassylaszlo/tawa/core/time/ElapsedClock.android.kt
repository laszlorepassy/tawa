package hu.repassylaszlo.tawa.core.time

import android.os.SystemClock

actual fun elapsedMillis(): Long = SystemClock.elapsedRealtime()
