package hu.repassylaszlo.tawa.onboarding

import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.scheduling.AlarmScheduler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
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
    fun `the page list includes the notifications page when the permission is applicable`() = runTest {
        val viewModel = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.SHOULD_REQUEST
            },
        )

        assertEquals(listOf(OnboardingPage.Intro, OnboardingPage.Permissions), viewModel.uiState.first().pages)
    }

    @Test
    fun `the page list is intro-only when the permission is not applicable, API 31-32`() = runTest {
        val viewModel = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.NOT_APPLICABLE
            },
        )

        assertEquals(listOf(OnboardingPage.Intro), viewModel.uiState.first().pages)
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

        coVerify(exactly = 1) { settingsStore.setOnboardingDone(any()) }
    }

    @Test
    fun `the page list is intro-only on API 31 fresh install, where nothing applies`() = runTest {
        val viewModel = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.NOT_APPLICABLE
            },
            alarmScheduler = mockk { every { canScheduleExactAlarms() } returns true },
        )

        assertEquals(listOf(OnboardingPage.Intro), viewModel.uiState.first().pages)
    }

    @Test
    fun `the page list includes the permissions page on API 31 with exact alarms revoked`() = runTest {
        val viewModel = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.NOT_APPLICABLE
            },
            alarmScheduler = mockk { every { canScheduleExactAlarms() } returns false },
        )

        assertEquals(listOf(OnboardingPage.Intro, OnboardingPage.Permissions), viewModel.uiState.first().pages)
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

    @Test
    fun `next advances the index by one`() = runTest {
        val viewModel = buildViewModel(
            notificationPermission = mockk {
                every { decide(any()) } returns NotificationPermissionDecision.SHOULD_REQUEST
            },
        )
        assertEquals(0, viewModel.uiState.first().index)

        viewModel.next()

        assertEquals(1, viewModel.uiState.first().index)
    }

    @Test
    fun `ticked presets are created before onboarding is marked done`() = runTest {
        val settingsStore = mockk<ReminderSettingsStore>(relaxUnitFun = true) {
            coEvery { hasRequestedNotificationPermission() } returns false
        }
        val presetCreator = mockk<PresetCreator>(relaxUnitFun = true)
        val viewModel = buildViewModel(settingsStore = settingsStore, presetCreator = presetCreator)

        viewModel.togglePreset(PracticePreset.TAWA)
        viewModel.togglePreset(PracticePreset.NGONDRO)
        val ticked = setOf(PracticePreset.TAWA, PracticePreset.NGONDRO)
        assertEquals(ticked + PracticePreset.DEFAULT, viewModel.uiState.first().presets)
        coVerify(exactly = 0) { presetCreator.create(any()) }
        viewModel.finish()

        coVerifyOrder {
            presetCreator.create(ticked)
            presetCreator.createDefault()
            settingsStore.setOnboardingDone(presetsSkipped = false)
        }
    }

    @Test
    fun `only the default practice starts ticked, and finishing without a tick creates nothing`() = runTest {
        val presetCreator = mockk<PresetCreator>(relaxUnitFun = true)
        val viewModel = buildViewModel(presetCreator = presetCreator)
        assertEquals(setOf(PracticePreset.DEFAULT), viewModel.uiState.first().presets)

        viewModel.togglePreset(PracticePreset.DEFAULT)
        assertEquals(emptySet(), viewModel.uiState.first().presets)

        viewModel.togglePreset(PracticePreset.TAWA)
        viewModel.togglePreset(PracticePreset.TAWA)
        viewModel.finish()

        coVerify(exactly = 0) { presetCreator.create(match { it.isNotEmpty() }) }
        coVerify(exactly = 0) { presetCreator.createDefault() }
    }

    private fun buildViewModel(
        notificationPermission: NotificationAccess = mockk {
            every { decide(any()) } returns NotificationPermissionDecision.GRANTED
        },
        settingsStore: ReminderSettingsStore = mockk(relaxUnitFun = true) {
            coEvery { hasRequestedNotificationPermission() } returns false
        },
        alarmScheduler: AlarmScheduler = mockk {
            every { canScheduleExactAlarms() } returns true
        },
        presetCreator: PresetCreator = mockk(relaxUnitFun = true),
    ) = OnboardingViewModel(notificationPermission, settingsStore, alarmScheduler, presetCreator)
}
