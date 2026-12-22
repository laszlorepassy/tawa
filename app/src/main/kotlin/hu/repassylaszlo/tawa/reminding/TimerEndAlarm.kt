package hu.repassylaszlo.tawa.reminding

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.localized
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CHANNEL_ID = "timer_end"
private const val NOTIFICATION_ID = 0x7A3A
private const val EXTRA_NAME = "name"
private const val EXTRA_END_AT = "endAt"
private const val ACTION_TIMER_END_TAP = "hu.repassylaszlo.tawa.action.TIMER_END_TAP"
private const val BUZZ_MILLIS = 400L
private const val PAUSE_MILLIS = 200L
private val VIBRATION = longArrayOf(0, BUZZ_MILLIS, PAUSE_MILLIS, BUZZ_MILLIS)

/** Longer than the chime: how long the receiver keeps the phone awake for one it plays itself. */
private const val CHIME_MILLIS = 7_000L

/**
 * The end of a meditation: a chiming, vibrating notification, posted by an alarm that fires even with the
 * phone locked. Where the alarm may come late, an open app is first; [finish] rings once for both.
 */
object TimerEndAlarm {
    /** The end that was rung or silenced last. */
    private val handled = AtomicLong(-1L)
    private var chime: MediaPlayer? = null

    /** [endAt] is on the `SystemClock.elapsedRealtime()` clock. */
    fun schedule(context: Context, endAt: Long, name: String? = null) {
        cancel(context)
        createChannel(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val operation = operation(context, name, endAt)
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAt, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAt, operation)
        }
    }

    /**
     * The sitting that ends at [endAt] is over: signals it, unless that was done already, and ends its Do Not
     * Disturb. `true` if the chime is played by the app itself, which then has to stay alive for it.
     */
    fun finish(context: Context, endAt: Long, name: String?): Boolean {
        if (handled.getAndSet(endAt) == endAt) return false
        context.getSystemService(AlarmManager::class.java).cancel(operation(context))
        ring(context, name)
        val playsItself = !channelSounds(context)
        if (playsItself) playChime(context)
        SittingDnd.end(context)
        return playsItself
    }

    /** No signal for the end at [endAt], and none left on screen if it was given. */
    fun silence(context: Context, endAt: Long) {
        handled.set(endAt)
        cancel(context)
    }

    private fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(operation(context))
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    /** With notifications, or this channel, turned off the system shows and plays nothing. */
    private fun channelSounds(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        val importance = manager.getNotificationChannel(CHANNEL_ID)?.importance
        return manager.areNotificationsEnabled() && importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun playChime(context: Context) {
        chime?.release()
        chime = createChime(context)?.apply { start() }
    }

    internal fun ring(context: Context, name: String? = null) {
        createChannel(context)
        val done = context.localized().getString(R.string.timer_done)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(name ?: done)
            .setContentText(done.takeIf { name != null })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(tapIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    /**
     * Opens the app, which then asks which practice the sitting was, if it has to. The action keeps this
     * `PendingIntent` apart from the other notifications' taps on the same Activity.
     */
    private fun tapIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_TIMER_END_TAP)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** One alarm at a time: the extras do not tell `PendingIntent`s apart, so any of them cancels it. */
    private fun operation(context: Context, name: String? = null, endAt: Long = 0L): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TimerEndReceiver::class.java).putExtra(EXTRA_NAME, name).putExtra(EXTRA_END_AT, endAt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Alarm usage, so the chime is heard at alarm volume even with notifications silenced. */
    private fun createChannel(context: Context) {
        val sound = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.chime}")
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.localized().getString(R.string.timer_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            setSound(sound, chimeAttributes())
            enableVibration(true)
            vibrationPattern = VIBRATION
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

/** The start and the end chime share these, so both follow the alarm volume. */
internal fun chimeAttributes(): AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/** `null` when there is no audio output. */
internal fun createChime(context: Context): MediaPlayer? =
    MediaPlayer.create(context, R.raw.chime, chimeAttributes(), AudioManager.AUDIO_SESSION_ID_GENERATE)

/**
 * Runs even when the countdown's process is gone, so it is also what ends [SittingDnd] for certain, and what
 * records a sitting that ends with the app closed.
 */
@AndroidEntryPoint
class TimerEndReceiver : BroadcastReceiver() {
    @Inject lateinit var sittingRecorder: SittingRecorder

    // A receiver has no scope of its own to inject one into; see RescheduleReceivers.
    @Suppress("InjectDispatcher")
    override fun onReceive(context: Context, intent: Intent) {
        val playsItself = TimerEndAlarm.finish(
            context,
            endAt = intent.getLongExtra(EXTRA_END_AT, 0L),
            name = intent.getStringExtra(EXTRA_NAME),
        )
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                sittingRecorder.settle()
                if (playsItself) delay(CHIME_MILLIS)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
