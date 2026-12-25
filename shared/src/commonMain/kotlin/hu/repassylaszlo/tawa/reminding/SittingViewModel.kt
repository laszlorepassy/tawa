package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.model.Practice
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The sitting as the app's screens see it. Scoped to the Activity, so changing the screen does not touch it; the
 * sitting itself is [SittingStore]'s and outlives this too.
 */
@Suppress("TooManyFunctions") // One for each thing the screens do with a sitting.
class SittingViewModel @Inject constructor(
    private val store: SittingStore,
    private val timer: SittingTimer,
    private val recorder: SittingRecorder,
    private val slotSittings: SlotSittings,
    private val settings: SittingSettingsStore,
) : ViewModel() {
    val running: StateFlow<Sitting?> = store.running
    val unassigned: StateFlow<List<Sitting>> = store.unassigned
    val outcome: StateFlow<SittingOutcome?> = recorder.outcome

    /** The text of the running sitting that is open. */
    val openText: StateFlow<SittingText?> = store.openText

    /** `null` until they are read. */
    val timedPractices: StateFlow<List<Practice>?> =
        recorder.timedPractices.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** How long the next sitting of each timed practice will be, by the id of the practice. */
    val lengths: StateFlow<Map<Long, Int>> =
        combine(recorder.timedPractices, settings.setups) { practices, setups ->
            practices.associate { it.id to setups.lengthOf(it) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        viewModelScope.launch { timer.followToEnd() }
        viewModelScope.launch { slotSittings.adoptOldSetup() }
    }

    /** The words of the running or just ended sitting. */
    @Composable
    fun words(): SittingWords {
        val sitting by running.collectAsState()
        val ended by outcome.collectAsState()
        return settings.words(sitting, ended)
    }

    /** The countdown of one reminder time. */
    fun startSlot(practiceId: Long, slotId: Long?) = start {
        slotSittings.plan(SittingSlot(practiceId, slotId))?.let { timer.start(it) }
    }

    /** A sitting of the practice, not at one of its reminder times. */
    fun start(practiceId: Long) = start {
        slotSittings.plan(practiceId)?.let { timer.start(it) }
    }

    /** The length of the next sittings of [practice]. */
    fun choose(practice: Practice, minutes: Int) {
        val choices = SetupChoices(minutes = minutes, practiceMinutes = practice.timerMinutes)
        viewModelScope.launch { settings.change(practice.setupKey, choices) }
    }

    /** `null` closes the open text. */
    fun open(text: SittingText?) = store.setOpenText(text)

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
