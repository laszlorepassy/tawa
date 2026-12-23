package hu.repassylaszlo.tawa.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

private const val SYNC_WORK_NAME = "sync"

/**
 * Tells the other devices what was recorded while the app is not open, if one is there. If not, the next opening of
 * the app does, so it is not tried again.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sync: Sync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        sync.once()
        return Result.success()
    }

    companion object {
        fun request(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<SyncWorker>().build()

        fun enqueue(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(SYNC_WORK_NAME, ExistingWorkPolicy.REPLACE, request())
        }
    }
}
