package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.isFromRecents
import hu.repassylaszlo.tawa.core.ui.localized
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.scheduling.SchedulingDaos
import hu.repassylaszlo.tawa.sync.SyncWorker
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.MalaCountDialog
import hu.repassylaszlo.tawa.tracking.NotificationEntryStatus
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val NO_OCCURRENCE_ID = -1L

/**
 * Opened by the "Yes" of a mantra practice's reminder: asks for the number of malas and stores it with the
 * answer. Leaving without a number records nothing and keeps the notification, so it can be answered later.
 */
@AndroidEntryPoint
class MalaCountActivity : ComponentActivity() {
    @Inject lateinit var schedulingDaos: SchedulingDaos

    @Inject lateinit var entryWriter: EntryWriter

    private var asking: Job? = null
    private var saving: Job? = null

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The question of this intent was answered or left then.
        if (savedInstanceState == null && intent.isFromRecents()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        } else {
            ask()
        }
    }

    /** A second reminder's "Yes" while the question is open asks for that reminder instead. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ask()
    }

    private fun ask() {
        val occurrenceId = intent.getLongExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, NO_OCCURRENCE_ID)
        asking?.cancel()
        asking = lifecycleScope.launch {
            val occurrence = schedulingDaos.reminderOccurrenceDao.findById(occurrenceId)
            val practice = occurrence?.let { schedulingDaos.practiceDao.findById(it.practiceId) }
            // The practice was deleted while its notification was showing: nothing to answer.
            if (practice == null) finish() else showQuestion(occurrenceId, practice.name)
        }
    }

    private fun showQuestion(occurrenceId: Long, practiceName: String) {
        setContent {
            TawaTheme {
                Surface(Modifier.fillMaxSize()) {
                    key(occurrenceId) {
                        MalaCountDialog(
                            practiceName = practiceName,
                            initial = null,
                            onConfirm = { malas -> save(occurrenceId, malas) },
                            onDismiss = { finish() },
                        )
                    }
                }
            }
        }
    }

    /** [EntryWriter] also takes the notification down once the answer is stored. */
    private fun save(occurrenceId: Long, malas: Int) {
        if (saving?.isActive == true) return
        saving = lifecycleScope.launch {
            entryWriter.answerOccurrence(occurrenceId, NotificationEntryStatus.COMPLETED, malas)
            SyncWorker.enqueue(applicationContext)
            finish()
        }
    }
}
