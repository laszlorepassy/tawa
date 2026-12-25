package hu.repassylaszlo.tawa.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

data class OnboardingUiState(
    val permission: NotificationPermissionDecision,
    val canScheduleExactAlarms: Boolean,
)

/** Before the first use: the permissions of the reminders, where the system has any. */
class OnboardingViewModel @Inject constructor(
    private val notificationAccess: NotificationAccess,
    private val settingsStore: ReminderSettingsStore,
    private val alarms: ReminderAlarms,
) : ViewModel() {
    // Whether it was asked before only tells two applicable states apart, so any value will do here.
    val hasPermissionToAsk: Boolean =
        notificationAccess.decide(hasRequestedBefore = false) != NotificationPermissionDecision.NOT_APPLICABLE ||
            !alarms.canScheduleExactAlarms()

    /** Seeded as if never asked before; the refresh in `init` corrects it once the flag is read. */
    private val permission = MutableStateFlow(notificationAccess.decide(hasRequestedBefore = false))

    private val canScheduleExactAlarms = MutableStateFlow(alarms.canScheduleExactAlarms())

    val uiState: StateFlow<OnboardingUiState> =
        combine(permission, canScheduleExactAlarms, ::OnboardingUiState).stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            OnboardingUiState(permission.value, canScheduleExactAlarms.value),
        )

    init {
        if (hasPermissionToAsk) refresh() else finish()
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

    fun finish() {
        viewModelScope.launch { settingsStore.setOnboardingDone() }
    }

    private suspend fun readPermission() {
        permission.value = notificationAccess.decide(settingsStore.hasRequestedNotificationPermission())
    }
}
