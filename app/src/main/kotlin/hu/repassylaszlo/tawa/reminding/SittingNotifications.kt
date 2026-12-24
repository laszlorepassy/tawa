package hu.repassylaszlo.tawa.reminding

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.localized

private const val RUNNING_CHANNEL_ID = "sitting"
private const val END_CHANNEL_ID = "sitting_end"
private const val END_SOUNDING_CHANNEL_ID = "sitting_end_sounding"

/** The end's channel before the signal could be chosen: a channel keeps the sound and vibration it was made with. */
private const val RETIRED_CHANNEL_ID = "timer_end"

/** What the notification area shows of a sitting: the countdown, then its end. */
internal object SittingNotifications {
    const val END_ID = 0x7A3A

    /** What a tap on them sends to [MainActivity]. */
    const val ACTION_TAP = "hu.repassylaszlo.tawa.action.TIMER_END_TAP"

    fun running(context: Context, name: String?, endAt: Long): Notification {
        val channelName = context.localized().getString(R.string.sitting_channel_name)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(RUNNING_CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_LOW),
        )
        return NotificationCompat.Builder(context, RUNNING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(name ?: channelName)
            .setContentText(channelName.takeIf { name != null })
            .setWhen(endAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(tapIntent(context))
            .build()
    }

    /** With a [sound], the notification plays it itself. */
    fun end(context: Context, name: String?, sound: GongSound?): Notification {
        val done = context.localized().getString(R.string.timer_done)
        return NotificationCompat.Builder(context, createEndChannel(context, sound))
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(name ?: done)
            .setContentText(done.takeIf { name != null })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setAutoCancel(true)
            .setContentIntent(tapIntent(context))
            .build()
    }

    /**
     * Opens the app, which then asks which practice the sitting was, if it has to. The action keeps this
     * `PendingIntent` apart from the other notifications' taps on the same Activity.
     */
    private fun tapIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_TAP)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** A channel keeps its sound for good, so each sound has its own, and only that of the chosen one is there. */
    private fun createEndChannel(context: Context, sound: GongSound?): String {
        val id = sound?.channelId ?: END_CHANNEL_ID
        val name = if (sound != null) R.string.timer_channel_sounding_name else R.string.timer_channel_name
        val channel = NotificationChannel(id, context.localized().getString(name), NotificationManager.IMPORTANCE_HIGH)
        channel.enableVibration(false)
        // By name: the channel keeps the address, and the resource's number may change with an update.
        val resources = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/raw"
        channel.setSound(sound?.let { Uri.parse("$resources/${it.file}") }, SIGNAL_ATTRIBUTES)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(RETIRED_CHANNEL_ID)
        if (sound != null) (GongSound.entries - sound).forEach { manager.deleteNotificationChannel(it.channelId) }
        manager.createNotificationChannel(channel)
        return id
    }

    /** The small bowl has the channel from before there was a choice. */
    private val GongSound.channelId: String
        get() = if (this == GongSound.SMALL_BOWL) END_SOUNDING_CHANNEL_ID else "${END_SOUNDING_CHANNEL_ID}_$file"
}
