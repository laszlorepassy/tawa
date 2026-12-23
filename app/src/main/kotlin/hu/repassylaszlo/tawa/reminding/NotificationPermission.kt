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
class NotificationPermission @Inject constructor(
    @ApplicationContext private val context: Context,
) : NotificationAccess {
    fun hasPermission(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt < RUNTIME_GATE_SDK ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    override fun decide(hasRequestedBefore: Boolean): NotificationPermissionDecision =
        decide(hasRequestedBefore, Build.VERSION.SDK_INT)

    fun decide(hasRequestedBefore: Boolean, sdkInt: Int): NotificationPermissionDecision =
        decideNotificationPermission(sdkInt, hasPermission(sdkInt), hasRequestedBefore)
}
