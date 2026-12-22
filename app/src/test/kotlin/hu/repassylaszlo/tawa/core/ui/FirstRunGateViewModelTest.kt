package hu.repassylaszlo.tawa.core.ui

import app.cash.turbine.test
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

@OptIn(ExperimentalCoroutinesApi::class)
class FirstRunGateViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** `null` until the stored flag has been read; a flow without replay stands for that wait. */
    @Test
    fun `startupState is null before the store's flow emits, then reflects the store`() = runTest {
        val upstream = MutableSharedFlow<Boolean>(replay = 0)
        val viewModel = viewModel(onboardingDone = upstream)

        viewModel.startupState.test {
            assertNull(awaitItem())

            upstream.emit(false)
            assertEquals(StartupState(onboardingDone = false), awaitItem())

            upstream.emit(true)
            assertEquals(StartupState(onboardingDone = true), awaitItem())
        }
    }

    @Test
    fun `startupState surfaces false for a fresh install`() = runTest {
        val viewModel = viewModel(onboardingDone = MutableStateFlow(false))

        viewModel.startupState.test {
            assertEquals(StartupState(onboardingDone = false), awaitItem())
        }
    }

    @Test
    fun `startupState surfaces true for an install that already completed onboarding`() = runTest {
        val viewModel = viewModel(onboardingDone = MutableStateFlow(true))

        viewModel.startupState.test {
            assertEquals(StartupState(onboardingDone = true), awaitItem())
        }
    }

    private fun viewModel(onboardingDone: Flow<Boolean>): FirstRunGateViewModel {
        val settingsStore = mockk<ReminderSettingsStore> {
            every { this@mockk.onboardingDone } returns onboardingDone
        }
        return FirstRunGateViewModel(settingsStore)
    }
}
