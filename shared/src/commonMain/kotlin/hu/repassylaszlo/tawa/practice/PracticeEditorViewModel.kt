package hu.repassylaszlo.tawa.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_MANTRA_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.domain.model.suggestedDailyGoal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val DEFAULT_MINUTE_OF_DAY = 480
internal const val MAX_EARLIER_MALAS = 999_999
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

class PracticeEditorViewModel @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PracticeEditorUiState())
    val uiState: StateFlow<PracticeEditorUiState> = _uiState.asStateFlow()

    private val _events = Channel<PracticeEditorEvent>(Channel.BUFFERED)
    val events: Flow<PracticeEditorEvent> = _events.receiveAsFlow()

    /** The form as the editor opened it. */
    private var pristineForm: PracticeEditorUiState = PracticeEditorUiState().formSignature()

    /** The only way the form changes, so that [PracticeEditorUiState.isDirty] always fits it. */
    private fun updateState(transform: (PracticeEditorUiState) -> PracticeEditorUiState) {
        _uiState.update { current ->
            val next = transform(current)
            next.copy(isDirty = next.formSignature() != pristineForm)
        }
    }

    /** Resets the form to a new practice. */
    fun startCreate() {
        val blank = PracticeEditorUiState()
        pristineForm = blank.formSignature()
        _uiState.value = blank
    }

    /** Loads the stored practice and its reminder times into the form. */
    fun startEdit(practiceId: Long) {
        viewModelScope.launch {
            val practice = practiceRepository.findById(practiceId) ?: return@launch
            val slots = practiceRepository.findSlotsFor(practiceId)
            val loaded = PracticeEditorUiState(
                practiceId = practice.id,
                name = practice.name,
                colorArgb = practice.colorArgb,
                notes = practice.notes.orEmpty(),
                timerMinutes = practice.timerMinutes,
                practiceType = practice.practiceType,
                chosenGoal = practice.dailyGoal,
                mantraGoal = practice.mantraGoal,
                earlierMalas = practiceRepository.findEarlierMalas(practiceId),
                slots = slots,
            )
            pristineForm = loaded.formSignature()
            _uiState.value = loaded
        }
    }

    /** Fills the form, under the [name] the template has in the language of the app. What it does not say stays. */
    fun useTemplate(template: PresetPractice, name: String) = updateState {
        it.copy(
            name = name,
            nameError = false,
            colorArgb = template.color.argb,
            practiceType = template.type,
            timerMinutes = template.timerMinutes,
            // As in an untouched form, the goal follows the reminder times, unless the template has one of its own.
            chosenGoal = template.dailyGoal.takeIf { goal -> goal != suggestedDailyGoal(template.reminders.size) },
            slots = template.toSlots(),
        )
    }

    fun onNameChange(value: String) = updateState { it.copy(name = value, nameError = false) }

    fun onColorChange(colorArgb: Int) = updateState { it.copy(colorArgb = colorArgb) }

    fun onNotesChange(value: String) = updateState { it.copy(notes = value) }

    fun onPracticeChange(action: PracticeAction) = updateState { state ->
        when (action) {
            is PracticeAction.Type -> state.copy(practiceType = action.type)
            is PracticeAction.TimerMinutes ->
                state.copy(timerMinutes = action.minutes.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES))

            is PracticeAction.DailyGoal ->
                state.copy(chosenGoal = action.target.coerceIn(MIN_DAILY_GOAL, MAX_DAILY_GOAL))

            is PracticeAction.EarlierMalas -> state.copy(earlierMalas = action.malas.coerceIn(0, MAX_EARLIER_MALAS))
            is PracticeAction.MantraGoal ->
                state.copy(mantraGoal = action.mantras.coerceIn(0, MAX_MANTRA_GOAL).takeIf { it > 0 })
        }
    }

    /** Changes one reminder time, given by its place in [PracticeEditorUiState.slots]. */
    fun onSlotAction(action: SlotAction) {
        updateState { state ->
            when (action) {
                SlotAction.Add -> addSlot(state)
                is SlotAction.Remove -> state.copy(slots = state.slots.filterIndexed { i, _ -> i != action.index })
                is SlotAction.SetEnabled -> {
                    val slots = withSlot(state.slots, action.index) { it.copy(enabled = action.enabled) }
                    state.copy(slots = slots)
                }

                is SlotAction.SetTime -> {
                    val bounded = action.minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
                    state.copy(slots = withSlot(state.slots, action.index) { it.copy(minuteOfDay = bounded) })
                }

                is SlotAction.SetTimerMinutes -> {
                    val bounded = action.minutes?.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES)
                    state.copy(slots = withSlot(state.slots, action.index) { it.copy(timerMinutes = bounded) })
                }
            }
        }
    }

    /** Refuses without a name, or with two reminders at the same time; the form says which. */
    fun save() {
        val state = _uiState.value
        if (nameMissing(state)) {
            updateState { it.copy(nameError = true) }
            return
        }
        // Checked and set at once, so a double tap cannot save a new practice twice.
        if (state.isSaving || hasRepeatedTime(state.slots)) return
        updateState { it.copy(isSaving = true) }
        viewModelScope.launch {
            val practice = Practice(
                id = state.practiceId ?: 0L,
                name = state.name.trim(),
                colorArgb = state.colorArgb,
                notes = state.notes.trim().ifBlank { null },
                archived = false,
                archivedAt = null,
                createdAt = timeProvider.now(),
                timerMinutes = state.timerMinutes,
                practiceType = state.practiceType,
                dailyGoal = state.dailyGoal,
                mantraGoal = state.mantraGoal,
            )
            val earlierMalas = state.earlierMalas
                .takeIf { state.practiceType == PracticeType.COUNT && it != pristineForm.earlierMalas }
            if (state.practiceId == null) {
                practiceRepository.create(practice, state.slots, earlierMalas)
            } else {
                practiceRepository.update(practice, state.slots, earlierMalas)
            }
            updateState { it.copy(isSaving = false) }
            _events.send(PracticeEditorEvent.Saved)
        }
    }
}

/** A new, unsaved slot (`id = 0`, as with [Practice.id]) at the first whole hour from 8:00 that is free. */
private fun addSlot(state: PracticeEditorUiState): PracticeEditorUiState {
    val newSlot = ReminderSlot(
        id = 0L,
        practiceId = state.practiceId ?: 0L,
        minuteOfDay = firstFreeTime(state.slots.map { it.minuteOfDay }.toSet()),
        enabled = true,
    )
    return state.copy(slots = state.slots + newSlot)
}

private fun firstFreeTime(taken: Set<Int>): Int {
    val hours = (0 until MINUTES_PER_DAY step MINUTES_PER_HOUR).map { (DEFAULT_MINUTE_OF_DAY + it) % MINUTES_PER_DAY }
    return (hours + (0 until MINUTES_PER_DAY)).firstOrNull { it !in taken } ?: DEFAULT_MINUTE_OF_DAY
}

private fun withSlot(slots: List<ReminderSlot>, index: Int, transform: (ReminderSlot) -> ReminderSlot) =
    slots.mapIndexed { i, slot -> if (i == index) transform(slot) else slot }

/** One change of a reminder time, given by its place in [PracticeEditorUiState.slots]. */
sealed interface SlotAction {
    data object Add : SlotAction
    data class Remove(val index: Int) : SlotAction
    data class SetEnabled(val index: Int, val enabled: Boolean) : SlotAction
    data class SetTime(val index: Int, val minuteOfDay: Int) : SlotAction

    /** `null`: as long as the practice's other sittings. */
    data class SetTimerMinutes(val index: Int, val minutes: Int?) : SlotAction
}

/** A change of what the practice is: its type, its timer or its earlier malas (by the type), and its daily goal. */
sealed interface PracticeAction {
    data class Type(val type: PracticeType) : PracticeAction
    data class TimerMinutes(val minutes: Int) : PracticeAction
    data class DailyGoal(val target: Int) : PracticeAction

    /** Zero is no goal. */
    data class MantraGoal(val mantras: Int) : PracticeAction
    data class EarlierMalas(val malas: Int) : PracticeAction
}

sealed interface PracticeEditorEvent {
    data object Saved : PracticeEditorEvent
}
