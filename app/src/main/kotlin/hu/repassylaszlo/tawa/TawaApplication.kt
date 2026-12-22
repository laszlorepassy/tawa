package hu.repassylaszlo.tawa

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.scheduling.WorkScheduler
import javax.inject.Inject

/**
 * Hilt's DI entry point. Implements [Configuration.Provider] so every `WorkManager` worker resolves through
 * [HiltWorkerFactory].
 */
@HiltAndroidApp
class TawaApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var sittingTimer: SittingTimer

    @Inject lateinit var workScheduler: WorkScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        if (!WorkManager.isInitialized()) WorkManager.initialize(this, workManagerConfiguration)
        workScheduler.scheduleAll()
        sittingTimer.resume()
        registerReceiver(ShutdownReceiver(sittingTimer), IntentFilter(Intent.ACTION_SHUTDOWN), RECEIVER_NOT_EXPORTED)
    }
}

/** A sitting's clock restarts with the phone, so what was sat is put away before that. */
private class ShutdownReceiver(private val sittingTimer: SittingTimer) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = sittingTimer.keepForRestart()
}
