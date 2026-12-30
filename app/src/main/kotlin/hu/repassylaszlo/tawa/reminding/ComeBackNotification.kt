package hu.repassylaszlo.tawa.reminding

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.localized
import javax.inject.Inject

/**
 * A channel of its own: what is in the channel of the reminders is posted again at each start, as the question of a
 * reminder time.
 */
private const val CHANNEL_ID = "come_back"

/** With the tag it cannot meet the id of a reminder. */
private const val TAG = "come_back"
private const val ID = 0

/** The notification of the come-back reminder. A tap opens the app. */
class ComeBackNotification @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    /** Whether it would be shown: notifications are allowed, and so is its channel. */
    fun canPost(): Boolean {
        val name = context.localized().getString(R.string.settings_come_back)
        // Creating a channel that exists changes nothing.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT),
        )
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission")
    fun post(): Boolean {
        if (!canPost()) return false
        val text = context.localized().getString(R.string.come_back_message)
        val open = Intent(context, MainActivity::class.java)
        open.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle("Tawa")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, ID, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
        manager.notify(TAG, ID, notification)
        return true
    }
}
