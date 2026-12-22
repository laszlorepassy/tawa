package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.di.ReconcilePeriodHours
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.time.millisUntilNextMidnight
import java.util.concurrent.TimeUnit
import javax.inject.Inject

internal const val RECONCILE_WORK_NAME = "reconcile-worker"
internal const val MIDNIGHT_SWEEP_WORK_NAME = "midnight-sweep-worker"

class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeProvider: TimeProvider,
    @ReconcilePeriodHours private val reconcilePeriodHours: Long,
) {
    fun scheduleAll() {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            RECONCILE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<ReconcileWorker>(reconcilePeriodHours, TimeUnit.HOURS).build(),
        )
        enqueueMidnightSweep(ExistingWorkPolicy.KEEP)
    }

    /** Enqueues the next sweep; called at the end of each. */
    fun scheduleNextMidnightSweep() = enqueueMidnightSweep(ExistingWorkPolicy.REPLACE)

    private fun enqueueMidnightSweep(policy: ExistingWorkPolicy) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            MIDNIGHT_SWEEP_WORK_NAME,
            policy,
            OneTimeWorkRequestBuilder<MidnightSweepWorker>()
                .setInitialDelay(timeProvider.millisUntilNextMidnight(), TimeUnit.MILLISECONDS)
                .build(),
        )
    }
}
