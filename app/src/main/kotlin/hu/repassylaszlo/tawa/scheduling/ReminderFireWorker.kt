package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.reminding.ActionIntentContract

/** The work [ReminderFireReceiver] enqueues; what it does is in [ReminderFireHandler]. */
@HiltWorker
class ReminderFireWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val handler: ReminderFireHandler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val occurrenceId = inputData.getLong(KEY_OCCURRENCE_ID, ActionIntentContract.NO_OCCURRENCE_ID)
        if (occurrenceId == ActionIntentContract.NO_OCCURRENCE_ID) return Result.failure()
        handler.fire(occurrenceId)
        return Result.success()
    }

    companion object {
        const val KEY_OCCURRENCE_ID = "occurrenceId"
    }
}
