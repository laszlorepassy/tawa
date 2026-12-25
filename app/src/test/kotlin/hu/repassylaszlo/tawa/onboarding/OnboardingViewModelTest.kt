package hu.repassylaszlo.tawa.onboarding

import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `where the system has nothing to ask for, onboarding is done by itself`() = runTest {
        val settingsStore = settingsStore()
        val viewModel = buildViewModel(notificationPermission = notApplicable(), settingsStore = settingsStore)

        assertFalse(viewModel.hasPermissionToAsk)
        coVerify(exactly = 1) { settingsStore.setOnboardingDone() }
    }

    @Test
    fun `a permission to ask for waits for the user, whether it is the notifications or the exact alarms`() = runTest {
        val settingsStore = settingsStore()
        val notifications = buildViewModel(settingsStore = settingsStore)
        val exactAlarms = buildViewModel(
            notificationPermission = notApplicable(),
            settingsStore = settingsStore,
            alarmScheduler = mockk { every { canScheduleExactAlarms() } returns false },
        )

        assertTrue(notifications.hasPermissionToAsk)
        assertTrue(exactAlarms.hasPermissionToAsk)
        coVerify(exactly = 0) { settingsStore.setOnboardingDone() }
    }

    @Test
    fun `all four permission decisions surface into the ui state`() = runTest {
        for (decision in NotificationPermissionDecision.entries) {
            val viewModel = buildViewModel(
                notificationPermission = mockk { every { decide(any()) } returns decision },
            )
            assertEquals(decision, viewModel.uiState.first().permission)
        }
    }

    @Test
    fun `recordRequestedNotificationPermission writes the flag and moves SHOULD_REQUEST to BLOCKED`() = runTest {
        var alreadyAsked = false
        val settingsStore = mockk<ReminderSettingsStore>(relaxUnitFun = true) {
            coEvery { hasRequestedNotificationPermission() } answers { alreadyAsked }
            coEvery { recordRequestedNotificationPermission() } answers { alreadyAsked = true }
        }
        val notificationPermission = mockk<NotificationAccess> {
            every { decide(any()) } answers {
                if (firstArg<Boolean>()) {
                    NotificationPermissionDecision.BLOCKED
                } else {
                    NotificationPermissionDecision.SHOULD_REQUEST
                }
            }
        }
        val viewModel = buildViewModel(notificationPermission = notificationPermission, settingsStore = settingsStore)
        assertEquals(NotificationPermissionDecision.SHOULD_REQUEST, viewModel.uiState.first().permission)

        viewModel.recordRequestedNotificationPermission()

        coVerify(exactly = 1) { settingsStore.recordRequestedNotificationPermission() }
        assertEquals(NotificationPermissionDecision.BLOCKED, viewModel.uiState.first().permission)
    }

    @Test
    fun `finish writes onboardingDone through the store regardless of the permission answer`() = runTest {
        val settingsStore = mockk<ReminderSettingsStore>(relaxUnitFun = true) {
            coEvery { hasRequestedNotificationPermission() } returns false
        }
        val viewModel = buildViewModel(settingsStore = settingsStore)

        viewModel.finish()

        coVerify(exactly = 1) { settingsStore.setOnboardingDone() }
    }

    @Test
    fun `refresh re-reads both the notification permission and exact-alarm eligibility from one call`() = runTest {
        var grantedInSystemSettings = false
        var exactAlarmsGrantedInSystemSettings = false
        val notificationPermission = mockk<NotificationAccess> {
            every { decide(any()) } answers {
                if (grantedInSystemSettings) {
                    NotificationPermissionDecision.GRANTED
                } else {
                    NotificationPermissionDecision.BLOCKED
                }
            }
        }
        val alarmScheduler = mockk<AlarmScheduler> {
            every { canScheduleExactAlarms() } answers { exactAlarmsGrantedInSystemSettings }
        }
        val viewModel = buildViewModel(notificationPermission = notificationPermission, alarmScheduler = alarmScheduler)
        assertEquals(NotificationPermissionDecision.BLOCKED, viewModel.uiState.first().permission)
        assertFalse(viewModel.uiState.first().canScheduleExactAlarms)

        grantedInSystemSettings = true
        exactAlarmsGrantedInSystemSettings = true
        viewModel.refresh()

        assertEquals(NotificationPermissionDecision.GRANTED, viewModel.uiState.first().permission)
        assertTrue(viewModel.uiState.first().canScheduleExactAlarms)
    }

    private fun notApplicable() = mockk<NotificationAccess> {
        every { decide(any()) } returns NotificationPermissionDecision.NOT_APPLICABLE
    }

    private fun settingsStore() = mockk<ReminderSettingsStore>(relaxUnitFun = true) {
        coEvery { hasRequestedNotificationPermission() } returns false
    }

    private fun buildViewModel(
        notificationPermission: NotificationAccess = mockk {
            every { decide(any()) } returns NotificationPermissionDecision.GRANTED
        },
        settingsStore: ReminderSettingsStore = settingsStore(),
        alarmScheduler: AlarmScheduler = mockk {
            every { canScheduleExactAlarms() } returns true
        },
    ) = OnboardingViewModel(notificationPermission, settingsStore, alarmScheduler)
}
