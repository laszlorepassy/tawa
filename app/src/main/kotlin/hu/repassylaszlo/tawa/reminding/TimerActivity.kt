package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.isFromRecents
import hu.repassylaszlo.tawa.core.ui.localized
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STATE_END = "timerEnd"

/**
 * A plain countdown, opened by the reminder notification's "Yes" action, then what was recorded of the sitting. Its
 * length is that of the practice, read when the action arrives; the time is answered at the end. Only Stop ends the
 * sitting: left with Back, it runs on and is on the Timer screen.
 */
@AndroidEntryPoint
@Suppress("TooManyFunctions")
class TimerActivity : ComponentActivity() {
    @Inject lateinit var daos: Daos

    @Inject lateinit var sittingTimer: SittingTimer

    @Inject lateinit var sittingRecorder: SittingRecorder

    @Inject lateinit var sittingStore: SittingStore

    @Inject lateinit var slotSittings: SlotSittings

    @Inject lateinit var sittingSettings: SittingSettingsStore

    /** `0` until the sitting's length has been read. */
    private var endAt = 0L
    private var starting: Job? = null

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            endAt = savedInstanceState.getLong(STATE_END)
        } else if (intent.isFromRecents()) {
            // The sitting of this intent was started: only what still runs is shown.
            val running = sittingStore.running.value
            if (running == null) {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
                return
            }
            endAt = running.endAt
        } else {
            takeReminderDown()
        }
        lifecycleScope.launch { sittingTimer.followToEnd() }
        // Still 0 after a recreation means the length was not read yet: start again.
        if (endAt != 0L) showCountdown() else startSession()
    }

    /** A second "Begin" while a countdown is showing stops that sitting and starts its own. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeReminderDown()
        startSession()
    }

    /** An action does not do it itself. The reminder stays unanswered until the sitting ends. */
    private fun takeReminderDown() = NotificationManagerCompat.from(this).cancel(intent.occurrenceId.toInt())

    private fun startSession() {
        starting?.cancel()
        if (endAt != 0L) sittingTimer.stop(endAt)
        endAt = 0L
        starting = lifecycleScope.launch {
            // A sitting started in the app that has just run out must not be lost to this one.
            sittingRecorder.settle()
            sittingRecorder.forgetOutcome()
            // Either is null when it was deleted while the notification was showing.
            val occurrence = daos.reminderOccurrenceDao
                .findById(intent.occurrenceId)
            val slot = occurrence?.sittingSlot()
            val plan = slot?.let { slotSittings.plan(it) } ?: SittingPlan(DEFAULT_TIMER_MINUTES, slot = slot)
            val sitting = sittingTimer.start(plan.copy(date = occurrence?.scheduledDate))
            endAt = sitting.endAt
            showCountdown()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_END, endAt)
    }

    /** With the time up, there is nothing left to run: any way out takes the end signal down. */
    override fun finish() {
        if (endAt != 0L && endAt <= SystemClock.elapsedRealtime()) sittingTimer.stop(endAt)
        super.finish()
    }

    /** What was sat stays on the screen; under one minute there is nothing to show. */
    private fun stopAndLeave() {
        sittingTimer.stop(endAt)
        lifecycleScope.launch {
            sittingRecorder.settle()
            if (sittingRecorder.outcome.value == null) finish()
        }
    }

    private fun closeAndLeave() {
        sittingRecorder.forgetOutcome()
        finish()
    }

    private fun showCountdown() {
        val target = endAt
        // 0 for one that is over, which has an empty ring.
        val sitting = sittingStore.running.value?.takeIf { it.endAt == target }
        val minutes = sitting?.minutes ?: 0
        setContent {
            TawaTheme {
                Surface(Modifier.fillMaxSize()) {
                    val running by sittingStore.running.collectAsState()
                    val outcome by sittingRecorder.outcome.collectAsState()
                    val words = sittingSettings.words(running, outcome)
                    val ended = outcome.takeIf { running == null }
                    if (ended == null) {
                        // Left open after the end, the screen goes off as any other.
                        if (running != null) KeepScreenOn()
                        val openText by sittingStore.openText.collectAsState()
                        Countdown(
                            target, minutes, ::stopAndLeave, Modifier.safeDrawingPadding(),
                            reading = SittingReading(words, openText, sittingStore::setOpenText),
                        )
                    } else {
                        SittingDone(
                            ended, sittingRecorder::keepNote, ::closeAndLeave, Modifier.safeDrawingPadding(),
                            sittingRecorder::addOvertime, words.dedication, sittingRecorder::countIn,
                        )
                    }
                }
            }
        }
    }
}
