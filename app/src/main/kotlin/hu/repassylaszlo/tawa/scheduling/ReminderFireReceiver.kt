package hu.repassylaszlo.tawa.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import hu.repassylaszlo.tawa.reminding.ActionIntentContract
import hu.repassylaszlo.tawa.reminding.occurrenceId

/** Receives every [AlarmScheduler] alarm. */
class ReminderFireReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrenceId = intent.occurrenceId
        if (occurrenceId == ActionIntentContract.NO_OCCURRENCE_ID) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            "fire-$occurrenceId",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<ReminderFireWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(workDataOf(ReminderFireWorker.KEY_OCCURRENCE_ID to occurrenceId))
                .build(),
        )
    }
}
