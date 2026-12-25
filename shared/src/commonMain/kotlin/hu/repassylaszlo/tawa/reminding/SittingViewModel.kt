package hu.repassylaszlo.tawa.reminding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The sitting as the app's screens see it. Scoped to the Activity, so changing the screen does not touch it; the
 * sitting itself is [SittingStore]'s and outlives this too.
 */
@Suppress("TooManyFunctions") // One for each thing the screens do with a sitting.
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

    /** The sitting whose opening text is on the screen. */
    val opening: StateFlow<SittingPlan?> = store.opening

    private val mutableMinutes = MutableStateFlow(store.lastMinutes ?: DEFAULT_TIMER_MINUTES)
    private val mutablePracticeId = MutableStateFlow<Long?>(null)

    /** What the Timer screen offers for the next free sitting: the length of the last one, until another is chosen. */
    val minutes: StateFlow<Int> = mutableMinutes.asStateFlow()

    /** The practice chosen for the free sittings; `null` when it is asked for after them. */
    val practiceId: StateFlow<Long?> = mutablePracticeId.asStateFlow()

    /** `null` until they are read. */
    val timedPractices: StateFlow<List<Practice>?> =
        recorder.timedPractices.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { timer.followToEnd() }
        viewModelScope.launch { running.filterNotNull().collect { mutableMinutes.value = it.minutes } }
    }

    /** The countdown of one reminder time, as long as it or its practice asks for. */
    fun startSlot(practiceId: Long, slotId: Long?) = start {
        practiceRepository.findById(practiceId)?.let { practice ->
            val minutes = practiceRepository.findSittingMinutes(practiceId, slotId) ?: practice.timerMinutes
            timer.open(SittingPlan(minutes, practice.name, SittingSlot(practiceId, slotId)))
        }
    }

    /** With the length and the practice chosen on the Timer screen. */
    fun startFree() = start {
        val practice = practiceId.value?.let { practiceRepository.findById(it) }?.takeIf { !it.archived }
        timer.open(SittingPlan(minutes.value, practice?.name, practiceId = practice?.id))
    }

    fun choose(minutes: Int) {
        mutableMinutes.value = minutes
    }

    fun choosePractice(practiceId: Long?) {
        mutablePracticeId.value = practiceId
    }

    /** The opening text was read. */
    fun begin() {
        viewModelScope.launch { timer.begin() }
    }

    /** Leaves the opening text without a sitting; a reminder's "Yes" stays. */
    fun cancelOpening() = store.setOpening(null)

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
