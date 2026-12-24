package hu.repassylaszlo.tawa.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.practice.toggled
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OnboardingPage { Intro, Permissions }

data class OnboardingUiState(
    val pages: List<OnboardingPage>,
    val index: Int,
    val permission: NotificationPermissionDecision,
    val canScheduleExactAlarms: Boolean,
    /** The ticks on the first page, at first only the default practice; [OnboardingViewModel.finish] acts on them. */
    val presets: Set<PracticePreset> = setOf(PracticePreset.DEFAULT),
) {
    val page: OnboardingPage get() = pages[index]
    val isLastPage: Boolean get() = index == pages.lastIndex
    val showsProgress: Boolean get() = pages.size > 1
}

class OnboardingViewModel @Inject constructor(
    private val notificationAccess: NotificationAccess,
    private val settingsStore: ReminderSettingsStore,
    private val alarms: ReminderAlarms,
    private val presetCreator: PresetCreator,
) : ViewModel() {
    // Whether it was asked before only tells two applicable states apart, so any value will do here.
    private val includesPermissionPage =
        notificationAccess.decide(hasRequestedBefore = false) != NotificationPermissionDecision.NOT_APPLICABLE ||
            !alarms.canScheduleExactAlarms()

    private val pages: List<OnboardingPage> = buildList {
        add(OnboardingPage.Intro)
        if (includesPermissionPage) add(OnboardingPage.Permissions)
    }

    private val index = MutableStateFlow(0)

    /** Seeded as if never asked before; the refresh in `init` corrects it once the flag is read. */
    private val permission = MutableStateFlow(notificationAccess.decide(hasRequestedBefore = false))

    private val canScheduleExactAlarms = MutableStateFlow(alarms.canScheduleExactAlarms())

    private val presets = MutableStateFlow(setOf(PracticePreset.DEFAULT))

    val uiState: StateFlow<OnboardingUiState> = combine(
        index,
        permission,
        canScheduleExactAlarms,
        presets,
    ) { currentIndex, decision, exactAlarms, ticked ->
        OnboardingUiState(pages, currentIndex, decision, exactAlarms, ticked)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        OnboardingUiState(pages, 0, permission.value, canScheduleExactAlarms.value),
    )

    init {
        refresh()
    }

    /** Not called on the last page. */
    fun next() {
        index.value += 1
    }

    /** Nothing is created yet, so a tick can be taken back until [finish]. */
    fun togglePreset(preset: PracticePreset) {
        presets.value = presets.value.toggled(preset)
    }

    /** Called on `ON_RESUME`: the user may be coming back from the system's settings. */
    fun refresh() {
        viewModelScope.launch {
            readPermission()
            canScheduleExactAlarms.value = alarms.canScheduleExactAlarms()
        }
    }

    /**
     * Called after the permission dialog, whatever the answer was: the flag means "we have asked", and the system does
     * not show the dialog again after a refusal.
     */
    fun recordRequestedNotificationPermission() {
        viewModelScope.launch {
            settingsStore.recordRequestedNotificationPermission()
            readPermission()
        }
    }

    /** Marks onboarding as done, whether or not a practice is created afterwards. */
    fun finish() {
        viewModelScope.launch {
            val ticked = presets.value
            val others = ticked - PracticePreset.DEFAULT
            if (others.isNotEmpty()) presetCreator.create(others)
            if (PracticePreset.DEFAULT in ticked) presetCreator.createDefault()
            settingsStore.setOnboardingDone(presetsSkipped = ticked.isEmpty())
        }
    }

    private suspend fun readPermission() {
        permission.value = notificationAccess.decide(settingsStore.hasRequestedNotificationPermission())
    }
}
