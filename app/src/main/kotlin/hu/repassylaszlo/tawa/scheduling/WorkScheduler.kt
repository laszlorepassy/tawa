package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.di.ReconcilePeriodHours
import java.util.concurrent.TimeUnit
import javax.inject.Inject

internal const val RECONCILE_WORK_NAME = "reconcile-worker"

/** What earlier versions may have left waiting. [ReconcileWorker] does the same every hour. */
internal val FORMER_WORK_NAMES = listOf("midnight-sweep-worker", "midnight-sweep-on-date-changed")

class WorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    @ReconcilePeriodHours private val reconcilePeriodHours: Long,
) {
    fun scheduleAll() {
        val workManager = WorkManager.getInstance(context)
        FORMER_WORK_NAMES.forEach { workManager.cancelUniqueWork(it) }
        workManager.enqueueUniquePeriodicWork(
            RECONCILE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<ReconcileWorker>(reconcilePeriodHours, TimeUnit.HOURS).build(),
        )
    }
}
