package hu.repassylaszlo.tawa.reminding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The sitting as the app's screens see it. Scoped to the Activity, so changing the screen does not touch it; the
 * sitting itself is [SittingStore]'s and outlives this too.
 */
class SittingViewModel @Inject constructor(
    private val store: SittingStore,
    private val timer: SittingTimer,
    private val recorder: SittingRecorder,
    private val practiceRepository: PracticeRepository,
    settings: SittingSettingsStore,
) : ViewModel() {
    val running: StateFlow<Sitting?> = store.running
    val unassigned: StateFlow<List<Sitting>> = store.unassigned
    val outcome: StateFlow<SittingOutcome?> = recorder.outcome
    val texts: Flow<Map<SittingText, SittingTextChoice>> = settings.texts

    /** What the Timer screen offers for the next free sitting. */
    val lastMinutes: Int get() = store.lastMinutes ?: DEFAULT_TIMER_MINUTES

    /** `null` until they are read. */
    val timedPractices: StateFlow<List<Practice>?> =
        recorder.timedPractices.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { timer.followToEnd() }
    }

    /** The countdown of one reminder time, as long as it or its practice asks for. */
    fun startSlot(practiceId: Long, slotId: Long?) = start {
        practiceRepository.findById(practiceId)?.let { practice ->
            val minutes = practiceRepository.findSittingMinutes(practiceId, slotId) ?: practice.timerMinutes
            timer.start(minutes, practice.name, SittingSlot(practiceId, slotId))
        }
    }

    fun startFree(minutes: Int) = start { timer.start(minutes) }

    fun stop() {
        running.value?.let { timer.stop(it.endAt) }
    }

    fun keepNote(sitting: SittingOutcome, note: String) = recorder.keepNote(sitting, note)

    fun addOvertime(sitting: SittingOutcome, minutes: Int) = recorder.addOvertime(sitting, minutes)

    fun closeOutcome() = recorder.forgetOutcome()

    /** `null` for "don't record". */
    fun assign(practiceId: Long?) {
        viewModelScope.launch { recorder.assign(practiceId) }
    }

    /** A running sitting is never replaced from here: it has to be stopped first. */
    private fun start(begin: suspend () -> Unit) {
        viewModelScope.launch {
            recorder.settle()
            if (running.value == null) {
                recorder.forgetOutcome()
                begin()
            }
        }
    }
}
