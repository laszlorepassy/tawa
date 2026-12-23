package hu.repassylaszlo.tawa.reminding

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

private const val NOTIFICATION_ID = 0x7A3B
private const val EXTRA_NAME = "name"
private const val EXTRA_END_AT = "endAt"

/**
 * In the foreground for the length of a sitting, so that its end can be heard: Android 17 mutes what an app plays
 * with no screen open, unless such a service was started from an open screen. For the main thread.
 */
class SittingService : Service() {
    private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        val notification = SittingNotifications.running(
            this,
            name = intent.getStringExtra(EXTRA_NAME),
            endAt = intent.getLongExtra(EXTRA_END_AT, 0L),
        )
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        running = this
        lastStartId = startId
        if (!wanted) leave()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (running === this) running = null
        super.onDestroy()
    }

    /** By the id, which spares a start that is on its way. */
    private fun leave() = stopSelf(lastStartId)

    /** Leaves the end's notification behind, unless the signal is cut short. */
    private fun signalEnd(name: String?, signal: SittingSignal) {
        startForeground(
            SittingNotifications.END_ID,
            SittingNotifications.end(this, name, sounding = false),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        SignalPlayer.play(this, signal) { completed ->
            stopForeground(if (completed) STOP_FOREGROUND_DETACH else STOP_FOREGROUND_REMOVE)
            leave()
        }
    }

    companion object {
        private var running: SittingService? = null

        /** `false` from [stop] on: a service that was asked for must still come up, or the system ends the app. */
        private var wanted = false

        /** [endAt] is the time of day, in epoch milliseconds, that the notification counts down to. */
        fun start(context: Context, name: String?, endAt: Long) {
            wanted = true
            val intent = Intent(context, SittingService::class.java)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_END_AT, endAt)
            try {
                context.startForegroundService(intent)
            } catch (_: ForegroundServiceStartNotAllowedException) {
                // The screen was closed meanwhile; signalEnd then has no service to use.
                wanted = false
            }
        }

        fun stop() {
            wanted = false
            running?.leave()
        }

        /** `false` without a running service, for example when the system ended the app during the sitting. */
        fun signalEnd(name: String?, signal: SittingSignal): Boolean {
            val service = running ?: return false
            service.signalEnd(name, signal)
            return true
        }
    }
}
