package hu.repassylaszlo.tawa.scheduling

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.portability.AutoBackup
import hu.repassylaszlo.tawa.reminding.ComeBackNotification
import hu.repassylaszlo.tawa.reminding.ComeBackReminder

@HiltWorker
@Suppress("LongParameterList")
class ReconcileWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val occurrenceResolver: OccurrenceResolver,
    private val occurrencePlanner: OccurrencePlanner,
    private val timeProvider: TimeProvider,
    private val autoBackup: AutoBackup,
    private val comeBack: ComeBackReminder,
    private val comeBackNotification: ComeBackNotification,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        occurrenceResolver.reconcile(timeProvider.now())
        occurrenceResolver.sweepMidnight(timeProvider.today())
        // The plan reaches a few days only, and the app may stay closed longer.
        occurrencePlanner.replanAll()
        // After the reminders, which do not wait for it.
        autoBackup.saveIfDue()
        // The last: it may ask the other devices first.
        if (comeBackNotification.canPost()) comeBack.soundIfDue(comeBackNotification::post)
        return Result.success()
    }
}
