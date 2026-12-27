package hu.repassylaszlo.tawa.reminding

import android.annotation.SuppressLint
import android.app.Notification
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
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import javax.inject.Inject

private const val REMINDER_CHANNEL_ID = "reminders"

/** Posts every reminder notification. */
class NotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderNotices {
    private val manager = NotificationManagerCompat.from(context)

    /**
     * [occurrenceId] is the notification's id and the request code of every [PendingIntent] below, as in
     * [hu.repassylaszlo.tawa.scheduling.AlarmScheduler].
     */
    override fun postReminder(
        occurrenceId: Long,
        practiceName: String,
        practiceType: PracticeType,
    ): Boolean {
        if (!canPost()) return false
        postToSystem(occurrenceId, buildNotification(context.localized(), occurrenceId, practiceName))
        return true
    }

    @SuppressLint("MissingPermission")
    private fun postToSystem(occurrenceId: Long, notification: Notification) {
        manager.notify(occurrenceId.toInt(), notification)
    }

    /** Takes down [occurrenceId]'s notification, if there is one. */
    override fun cancel(occurrenceId: Long) {
        manager.cancel(occurrenceId.toInt())
    }

    /** Whether a notification would be shown: they are allowed, and so is this channel. */
    fun canPost(): Boolean = canPost(context.localized())

    private fun canPost(ctx: Context): Boolean {
        ensureChannel(ctx)
        if (!manager.areNotificationsEnabled()) return false
        val importance = manager.getNotificationChannel(REMINDER_CHANNEL_ID)?.importance
            ?: NotificationManager.IMPORTANCE_DEFAULT
        return importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Creating a channel that exists changes nothing, not even what the user set for it. */
    private fun ensureChannel(ctx: Context) {
        manager.createNotificationChannel(
            NotificationChannel(
                REMINDER_CHANNEL_ID,
                ctx.getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    /** [onlyAlertOnce] is for a notification that is already in the area: posted again, it does not sound or pop up. */
    private fun buildNotification(
        ctx: Context,
        occurrenceId: Long,
        practiceName: String,
        onlyAlertOnce: Boolean = false,
    ): Notification =
        NotificationCompat.Builder(ctx, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(practiceName)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(onlyAlertOnce)
            .setAutoCancel(false)
            .setContentIntent(contentIntent(ctx, occurrenceId))
            .build()

    /**
     * A tap on the notification opens the app at this time's question; an open [MainActivity] is reused. There are no
     * buttons: the answers are in the question.
     */
    private fun contentIntent(ctx: Context, occurrenceId: Long): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            occurrenceId.toInt(),
            reminderTapIntent(ctx, occurrenceId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * Posts the reminders still in the notification area again, which an earlier version had with buttons. Those
     * buttons led to screens that no longer exist; posted again, the notification has none. This runs at every start,
     * so it is silent: the reminder already in the area does not sound again.
     */
    fun refreshOldNotifications() {
        val ctx = context.localized()
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        system.activeNotifications
            .filter { it.notification.channelId == REMINDER_CHANNEL_ID }
            .forEach { old ->
                val title = old.notification.extras.getCharSequence(Notification.EXTRA_TITLE) ?: return@forEach
                val id = old.id.toLong()
                manager.notify(old.tag, old.id, buildNotification(ctx, id, title.toString(), onlyAlertOnce = true))
            }
    }
}

/** What [NotificationPoster.contentIntent] opens: the app at [occurrenceId]'s question; on its own for the test. */
internal fun reminderTapIntent(ctx: Context, occurrenceId: Long): Intent {
    val intent = Intent(ctx, MainActivity::class.java)
    intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
    intent.putExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, true)
    intent.putExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, occurrenceId)
    return intent
}
