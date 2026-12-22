package hu.repassylaszlo.tawa.reminding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The first API level with a notification permission. */
private const val RUNTIME_GATE_SDK = 33

enum class NotificationPermissionDecision {
    /** API 31-32, where notifications need no permission. */
    NOT_APPLICABLE,

    GRANTED,

    /** Not granted and never asked for: the dialog can be shown. */
    SHOULD_REQUEST,

    /** Not granted and asked for before: the system does not show the dialog again, only its settings are left. */
    BLOCKED,
}

/**
 * Whether it was asked for before stands in for `shouldShowRequestPermissionRationale`, which needs an Activity and
 * cannot tell "never asked" from "blocked".
 */
fun decideNotificationPermission(
    sdkInt: Int,
    hasPermission: Boolean,
    hasRequestedBefore: Boolean,
): NotificationPermissionDecision = when {
    sdkInt < RUNTIME_GATE_SDK -> NotificationPermissionDecision.NOT_APPLICABLE
    hasPermission -> NotificationPermissionDecision.GRANTED
    hasRequestedBefore -> NotificationPermissionDecision.BLOCKED
    else -> NotificationPermissionDecision.SHOULD_REQUEST
}

/** Where the notification permission stands. */
class NotificationPermission @Inject constructor(@ApplicationContext private val context: Context) {
    fun hasPermission(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt < RUNTIME_GATE_SDK ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun decide(hasRequestedBefore: Boolean, sdkInt: Int = Build.VERSION.SDK_INT): NotificationPermissionDecision =
        decideNotificationPermission(sdkInt, hasPermission(sdkInt), hasRequestedBefore)
}
