package hu.repassylaszlo.tawa.reminding

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import hu.repassylaszlo.tawa.sync.SyncWorker

private const val NO_OCCURRENCE_ID = -1L

/** Takes a reminder notification's buttons that answer without opening the app. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrenceId = intent.getLongExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, NO_OCCURRENCE_ID)
        if (occurrenceId == NO_OCCURRENCE_ID) return
        val status = when (intent.action) {
            ActionIntentContract.ACTION_YES -> AnswerWorker.STATUS_COMPLETED
            ActionIntentContract.ACTION_NO -> AnswerWorker.STATUS_MISSED
            else -> return
        }
        WorkManager.getInstance(context)
            .beginUniqueWork("answer-$occurrenceId", ExistingWorkPolicy.KEEP, answerRequest(occurrenceId, status))
            .then(SyncWorker.request())
            .enqueue()
    }

    private fun answerRequest(occurrenceId: Long, status: String): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<AnswerWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(workDataOf(AnswerWorker.KEY_OCCURRENCE_ID to occurrenceId, AnswerWorker.KEY_STATUS to status))
            .build()
}
