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
private const val NO_ACTION_ICON = 0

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
        postToSystem(occurrenceId, buildNotification(context.localized(), occurrenceId, practiceName, practiceType))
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

    private fun buildNotification(
        ctx: Context,
        occurrenceId: Long,
        practiceName: String,
        practiceType: PracticeType,
    ): Notification =
        NotificationCompat.Builder(ctx, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(practiceName)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setContentIntent(contentIntent(ctx, occurrenceId))
            .addAction(action(ctx, occurrenceId, ActionIntentContract.ACTION_LATER, R.string.notification_action_later))
            .addAction(action(ctx, occurrenceId, ActionIntentContract.ACTION_NO, R.string.notification_action_no))
            .addAction(yesAction(ctx, occurrenceId, practiceType))
            .build()

    /**
     * A tap on the notification opens Today and leaves the notification where it is; an open [MainActivity] is reused.
     */
    private fun contentIntent(ctx: Context, occurrenceId: Long): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            occurrenceId.toInt(),
            reminderTapIntent(ctx),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun action(
        ctx: Context,
        occurrenceId: Long,
        actionString: String,
        labelRes: Int,
    ): NotificationCompat.Action {
        // Not chained: in unit tests the stubbed `Intent` methods return null.
        val intent = Intent(actionString)
        intent.setClassName(ctx.packageName, ActionIntentContract.ACTION_RECEIVER_CLASS)
        intent.putExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, occurrenceId)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val pendingIntent = PendingIntent.getBroadcast(ctx, occurrenceId.toInt(), intent, flags)
        return NotificationCompat.Action(NO_ACTION_ICON, ctx.getString(labelRes), pendingIntent)
    }

    /**
     * "Yes" opens its screen directly: Android 12+ forbids starting an Activity from a notification action's
     * BroadcastReceiver, so [TimerActivity] and [MalaCountActivity] see to the answer themselves.
     * What is only done or not needs no screen.
     */
    private fun yesAction(ctx: Context, occurrenceId: Long, practiceType: PracticeType): NotificationCompat.Action {
        val screen = when (practiceType) {
            PracticeType.TIMED -> TimerActivity::class.java
            PracticeType.COUNT -> MalaCountActivity::class.java
            PracticeType.UNTIMED ->
                return action(ctx, occurrenceId, ActionIntentContract.ACTION_YES, R.string.notification_action_yes)
        }
        val title = if (practiceType == PracticeType.TIMED) R.string.timer_begin else R.string.notification_action_yes
        val intent = Intent(ActionIntentContract.ACTION_YES)
        intent.setClass(ctx, screen)
        intent.putExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, occurrenceId)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val pendingIntent = PendingIntent.getActivity(ctx, occurrenceId.toInt(), intent, flags)
        return NotificationCompat.Action(NO_ACTION_ICON, ctx.getString(title), pendingIntent)
    }
}

/** What [NotificationPoster.contentIntent] opens; on its own for the test. */
internal fun reminderTapIntent(ctx: Context): Intent {
    val intent = Intent(ctx, MainActivity::class.java)
    intent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
    intent.putExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, true)
    return intent
}
