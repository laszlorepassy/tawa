package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.practice.PracticeRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

@OptIn(ExperimentalCoroutinesApi::class)
class SittingViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a sitting started at a reminder time is as long as that time asks for`() {
        val store = mockk<SittingStore>(relaxed = true) { every { running } returns MutableStateFlow(null) }
        val timer = mockk<SittingTimer>(relaxed = true)
        val recorder = mockk<SittingRecorder>(relaxed = true) { every { timedPractices } returns flowOf(emptyList()) }
        val practices = mockk<PracticeRepository> {
            coEvery { findById(1) } returns mockk { every { name } returns "Meditate" }
            coEvery { findSittingMinutes(1, 7) } returns 10
        }

        SittingViewModel(store, timer, recorder, practices, mockk(relaxed = true)).startSlot(practiceId = 1, slotId = 7)

        coVerify { timer.start(SittingPlan(10, "Meditate", SittingSlot(1, 7))) }
    }
}
