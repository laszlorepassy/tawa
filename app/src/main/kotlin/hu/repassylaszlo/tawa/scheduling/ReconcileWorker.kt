package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.portability.AutoBackup

@HiltWorker
class ReconcileWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val occurrenceResolver: OccurrenceResolver,
    private val timeProvider: TimeProvider,
    private val autoBackup: AutoBackup,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        occurrenceResolver.reconcile(timeProvider.now())
        occurrenceResolver.sweepMidnight(timeProvider.today())
        // The last, because the reminders do not wait for it.
        autoBackup.saveIfDue()
        return Result.success()
    }
}
