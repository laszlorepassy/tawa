package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val mutableChoice = MutableStateFlow(store.freeChoice)

    /** `null` until they are read. */
    val timedPractices: StateFlow<List<Practice>?> =
        recorder.timedPractices.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The next free sitting: its practice is the last choice, or the only one there is. */
    val choice: StateFlow<TimerChoice> =
        combine(mutableChoice, recorder.freePractices, settings.setups, ::timerChoice)
            .stateIn(viewModelScope, SharingStarted.Eagerly, TimerChoice(store.lastMinutes ?: DEFAULT_TIMER_MINUTES))

    init {
        viewModelScope.launch { timer.followToEnd() }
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

    /** As the Timer screen is set; [openName] is shown until there is a practice for the open ones. */
    fun startFree(openName: String) = start {
        val setups = settings.setups.first()
        val next = timerChoice(mutableChoice.value, recorder.freePractices.first(), setups)
        val practice = next.practice
        // Else it would be the length of any other sitting next time.
        if (practice == null) keepMinutes(next, next.minutes)
        timer.start(
            SittingPlan(
                next.minutes,
                practice?.name ?: next.open?.name ?: openName,
                practiceId = practice?.id,
                isOpen = practice == null,
                setup = setups.of(next.setupKey),
            ),
        )
    }

    /** The length of the sittings of the practice chosen now. */
    fun choose(minutes: Int) {
        val chosen = choice.value
        viewModelScope.launch { keepMinutes(chosen, minutes) }
    }

    private suspend fun keepMinutes(choice: TimerChoice, minutes: Int) =
        settings.change(choice.setupKey, SetupChoices(minutes = minutes, practiceMinutes = choice.practiceMinutes))

    fun choosePractice(practiceId: Long?) {
        store.freeChoice = FreeChoice(practiceId)
        mutableChoice.value = store.freeChoice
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

    /** `null` is an open sitting. Without a choice that still holds, it is the only practice there is. */
    private fun practiceOf(choice: FreeChoice?, practices: List<Practice>): Practice? {
        val chosen = practices.find { it.id == choice?.practiceId }
        val isOpen = choice != null && choice.practiceId == null
        return chosen ?: practices.singleOrNull()?.takeIf { !isOpen }
    }

    private fun timerChoice(chosen: FreeChoice?, free: FreePractices, setups: SittingSetups): TimerChoice {
        val practice = practiceOf(chosen, free.practices)
        val choice = TimerChoice(practiceId = practice?.id, practices = free.practices, open = free.open)
        val minutes = setups.minutesOf(choice.setupKey, choice.practiceMinutes)
            ?: practice?.timerMinutes
            ?: store.lastMinutes
            ?: DEFAULT_TIMER_MINUTES
        return choice.copy(minutes = minutes)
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
