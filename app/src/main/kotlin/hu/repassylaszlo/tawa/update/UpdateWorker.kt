package hu.repassylaszlo.tawa.update

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.NotificationManager
import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.reminding.SittingStore
import java.util.concurrent.TimeUnit

private const val PERIOD_HOURS = 3L

/** Looks for a new version while the app is not open, and installs it when its time has come. */
@HiltWorker
class UpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val updates: Updates,
    private val selfUpdate: SelfUpdate,
    private val sittings: SittingStore,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Without the permission or in a build from the source it could not install anything.
        if (!selfUpdate.isAvailable) return Result.success()
        selfUpdate.refreshAllowed()
        if (!selfUpdate.isAllowed.value) return Result.success()
        val installed = applicationContext.installedBuild()
        updates.look(installed)
        selfUpdate.prepare(installed)
        selfUpdate.installIfDue(installed, ::isUnused)
        return Result.success()
    }

    /** The update closes the app, and takes its notifications away: a reminder may still wait for its answer. */
    private fun isUnused(): Boolean {
        val process = RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        val notifications = applicationContext.getSystemService(NotificationManager::class.java).activeNotifications
        return process.importance > RunningAppProcessInfo.IMPORTANCE_VISIBLE &&
            notifications.isEmpty() &&
            sittings.running.value == null
    }

    companion object {
        /** On Wi-Fi, or another network that costs nothing. */
        fun request(): PeriodicWorkRequest = PeriodicWorkRequestBuilder<UpdateWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .build()
    }
}
