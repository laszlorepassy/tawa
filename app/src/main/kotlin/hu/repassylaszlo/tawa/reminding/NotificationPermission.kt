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
 * cannot tell "never asked" from "blocked". Reminders that are turned off in the system's settings, with or without
 * the permission, are [NotificationPermissionDecision.BLOCKED] too: only there can they be turned on again.
 */
fun decideNotificationPermission(
    sdkInt: Int,
    hasPermission: Boolean,
    hasRequestedBefore: Boolean,
    canPost: Boolean = true,
): NotificationPermissionDecision = when {
    !canPost && (sdkInt < RUNTIME_GATE_SDK || hasPermission) -> NotificationPermissionDecision.BLOCKED
    sdkInt < RUNTIME_GATE_SDK -> NotificationPermissionDecision.NOT_APPLICABLE
    hasPermission -> NotificationPermissionDecision.GRANTED
    hasRequestedBefore -> NotificationPermissionDecision.BLOCKED
    else -> NotificationPermissionDecision.SHOULD_REQUEST
}

/** Whether the reminders can reach the user. */
class NotificationPermission @Inject constructor(
    @ApplicationContext private val context: Context,
    private val poster: NotificationPoster,
) : NotificationAccess {
    fun hasPermission(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt < RUNTIME_GATE_SDK ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    override fun decide(hasRequestedBefore: Boolean): NotificationPermissionDecision =
        decide(hasRequestedBefore, Build.VERSION.SDK_INT)

    fun decide(hasRequestedBefore: Boolean, sdkInt: Int): NotificationPermissionDecision =
        decideNotificationPermission(sdkInt, hasPermission(sdkInt), hasRequestedBefore, poster.canPost())
}
