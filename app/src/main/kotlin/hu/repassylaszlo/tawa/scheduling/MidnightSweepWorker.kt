package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.core.time.TimeProvider

@HiltWorker
class MidnightSweepWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val occurrenceResolver: OccurrenceResolver,
    private val timeProvider: TimeProvider,
    private val workScheduler: WorkScheduler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        occurrenceResolver.sweepMidnight(timeProvider.today())
        workScheduler.scheduleNextMidnightSweep()
        return Result.success()
    }
}
