package hu.repassylaszlo.tawa.practice

import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.domain.model.highestDailyGoal
import hu.repassylaszlo.tawa.domain.model.suggestedDailyGoal

/** The practice editor's form. */
data class PracticeEditorUiState(
    val practiceId: Long? = null,
    val name: String = "",
    val colorArgb: Int = PracticePalette.DEFAULT,
    val notes: String = "",
    val timerMinutes: Int = DEFAULT_TIMER_MINUTES,
    val practiceType: PracticeType = PracticeType.TIMED,
    /** `null` until a goal is set by hand: a new practice's goal then follows its reminder times. */
    val chosenGoal: Int? = null,
    /** Malas from before the app; of a mantra practice only. */
    val earlierMalas: Int = 0,
    /** As in [hu.repassylaszlo.tawa.domain.model.Practice]; kept, but not shown, while it is not a mantra practice. */
    val mantraGoal: Int? = null,
    /** Includes the ones an earlier version switched off, which are neither shown nor ring. */
    val slots: List<ReminderSlot> = emptyList(),
    val nameError: Boolean = false,
    val isSaving: Boolean = false,
    /**
     * Whether the form differs from the one the editor opened with; leaving then asks first. Set by
     * [PracticeEditorViewModel] alone.
     */
    val isDirty: Boolean = false,
) {
    private val reminderCount: Int get() = slots.count { it.enabled }

    val highestGoal: Int get() = highestDailyGoal(practiceType, reminderCount)

    /** Never more than can be done, even if the goal was set before the type or the reminder times were changed. */
    val dailyGoal: Int get() = (chosenGoal ?: suggestedDailyGoal(reminderCount)).coerceAtMost(highestGoal)
}

/** What the user can edit: every other field is set to a fixed value, so it does not count as a change. */
fun PracticeEditorUiState.formSignature(): PracticeEditorUiState = copy(
    nameError = false,
    isSaving = false,
    isDirty = false,
)

/** A practice needs a name, and one of only spaces is none. */
fun nameMissing(state: PracticeEditorUiState): Boolean = state.name.isBlank()

/** One practice cannot have two reminders at the same time. The ones that are not shown move out of the way. */
fun hasRepeatedTime(slots: List<ReminderSlot>): Boolean =
    slots.enabledTimes().size < slots.count { it.enabled }

/** The times that ring, in minutes since midnight. */
internal fun List<ReminderSlot>.enabledTimes(): Set<Int> = filter { it.enabled }.map { it.minuteOfDay }.toSet()
