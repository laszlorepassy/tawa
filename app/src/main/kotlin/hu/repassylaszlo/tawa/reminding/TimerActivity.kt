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
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.isFromRecents
import hu.repassylaszlo.tawa.core.ui.localized
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val STATE_END = "timerEnd"

/**
 * A plain countdown, opened by the reminder notification's "Yes" action, then what was recorded of the sitting. Its
 * length is that of the answered reminder time, read when the answer arrives. An opening text comes first, and the time
 * starts when that was read. Only Stop ends the sitting: left with Back, it runs on and is on the Timer screen.
 */
@AndroidEntryPoint
@Suppress("TooManyFunctions")
class TimerActivity : ComponentActivity() {
    @Inject lateinit var daos: Daos

    @Inject lateinit var sittingTimer: SittingTimer

    @Inject lateinit var sittingRecorder: SittingRecorder

    @Inject lateinit var sittingStore: SittingStore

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
            // The answer of this intent is recorded, and its sitting was started: only what still runs is shown.
            val running = sittingStore.running.value
            if (running == null && sittingStore.opening.value == null) {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
                return
            }
            endAt = running?.endAt ?: 0L
        } else {
            recordYes(intent)
        }
        lifecycleScope.launch { sittingTimer.followToEnd() }
        val isWaiting = sittingStore.opening.value != null && (savedInstanceState != null || intent.isFromRecents())
        when {
            endAt != 0L -> showCountdown()
            isWaiting -> showOpening()
            // Still 0 after a recreation means the length was not read yet: start again, without recording the
            // answer a second time.
            else -> startSession()
        }
    }

    /** A second "Yes" while a countdown is showing records that slot and restarts the timer. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recordYes(intent)
        startSession()
    }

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
            val practice = occurrence?.let { daos.practiceDao.findById(it.practiceId) }
            val minutes = occurrence
                ?.let { daos.reminderSlotDao.findSittingMinutes(it.practiceId, it.slotId) }
            val sitting = sittingTimer.open(
                SittingPlan(
                    minutes = minutes ?: DEFAULT_TIMER_MINUTES,
                    name = practice?.name,
                    slot = occurrence?.let { SittingSlot(it.practiceId, it.slotId) },
                    recorded = true,
                    date = occurrence?.scheduledDate,
                ),
            )
            if (sitting == null) showOpening() else showCountdown(sitting)
        }
    }

    private fun showCountdown(started: Sitting) {
        endAt = started.endAt
        showCountdown()
    }

    /** Left with Back, the text waits on the Timer screen. */
    private fun showOpening() {
        val name = sittingStore.opening.value?.name
        setContent {
            TawaTheme {
                Surface(Modifier.fillMaxSize()) {
                    SittingOpening(
                        sittingSettings.texts.words().opening, ::beginSitting, ::cancelOpening,
                        Modifier.safeDrawingPadding(), name,
                    )
                }
            }
        }
    }

    private fun beginSitting() {
        lifecycleScope.launch { sittingTimer.begin()?.let(::showCountdown) }
    }

    private fun cancelOpening() {
        sittingStore.setOpening(null)
        finish()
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

    private fun stopAndLeave() {
        sittingTimer.stop(endAt)
        finish()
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
                    val words = sittingSettings.texts.words()
                    val ended = outcome.takeIf { running == null }
                    if (ended == null) {
                        // Left open after the end, the screen goes off as any other.
                        if (running != null) KeepScreenOn()
                        Countdown(
                            target, minutes, ::stopAndLeave, Modifier.safeDrawingPadding(),
                        )
                    } else {
                        SittingDone(
                            ended, sittingRecorder::keepNote, ::closeAndLeave, Modifier.safeDrawingPadding(),
                            sittingRecorder::addOvertime, words.dedication,
                        )
                    }
                }
            }
        }
    }
}

private fun Context.recordYes(source: Intent) {
    val answer = Intent(source)
    answer.setClassName(packageName, ActionIntentContract.ACTION_RECEIVER_CLASS)
    sendBroadcast(answer)
}
