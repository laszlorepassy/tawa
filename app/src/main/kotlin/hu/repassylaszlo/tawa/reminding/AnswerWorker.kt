package hu.repassylaszlo.tawa.reminding

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.NotificationEntryStatus
import javax.inject.Inject

/** Writes the answer given on a reminder notification. */
class AnswerResponder @Inject constructor(private val entryWriter: EntryWriter) {
    /** [status] is [AnswerWorker.STATUS_COMPLETED] ("Yes") or [AnswerWorker.STATUS_MISSED] ("No"). */
    suspend fun answer(occurrenceId: Long, status: String) {
        val notificationStatus = when (status) {
            AnswerWorker.STATUS_COMPLETED -> NotificationEntryStatus.COMPLETED
            AnswerWorker.STATUS_MISSED -> NotificationEntryStatus.MISSED
            else -> return
        }
        entryWriter.answerOccurrence(occurrenceId, notificationStatus)
    }
}

/** The work [ActionReceiver] enqueues; what it does is in [AnswerResponder]. */
@HiltWorker
class AnswerWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val responder: AnswerResponder,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val occurrenceId = inputData.getLong(KEY_OCCURRENCE_ID, NO_OCCURRENCE_ID)
        val status = inputData.getString(KEY_STATUS)
        if (occurrenceId == NO_OCCURRENCE_ID || status == null) return Result.failure()
        responder.answer(occurrenceId, status)
        return Result.success()
    }

    companion object {
        const val KEY_OCCURRENCE_ID = "occurrenceId"
        const val KEY_STATUS = "status"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_MISSED = "MISSED"
        private const val NO_OCCURRENCE_ID = -1L
    }
}
