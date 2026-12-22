package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.expectedTimeOnDevice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.practice.newPractice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SW_600DP_WIDTH = 600
private const val SW_600DP_HEIGHT = 1_000
private const val MORNING_MINUTE = 8 * 60
private const val EVENING_MINUTE = 20 * 60
private const val ANSWER_BUTTON_COUNT_PER_PRACTICE = 2

@RunWith(AndroidJUnit4::class)
class TodayAdaptiveComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
        viewModel = fixture.todayViewModel()
    }

    @After
    fun tearDown() = fixture.close()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    @Test
    fun todayScreenRendersAMultiSlotPracticeWithoutClippingAtSw600dp() = runBlocking {
        val slots = listOf(
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = EVENING_MINUTE, enabled = true),
        )
        fixture.practiceRepository.create(newPractice("Stretch"), slots)
        viewModel.awaitOneRowWithSlots(2)

        composeTestRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.WindowSize(DpSize(SW_600DP_WIDTH.dp, SW_600DP_HEIGHT.dp)),
            ) {
                TodayRoute(onManagePractices = {}, viewModel = viewModel)
            }
        }
        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).performClick()

        val morningNode = composeTestRule.onNodeWithText(
            expectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM"),
            substring = true,
        )
        val eveningNode = composeTestRule.onNodeWithText(
            expectedTimeOnDevice(inTwentyFourHour = "20:00", inTwelveHour = "8:00 PM"),
            substring = true,
        )
        morningNode.assertIsDisplayed()
        eveningNode.assertIsDisplayed()

        val morningBounds = morningNode.fetchSemanticsNode().boundsInRoot
        val eveningBounds = eveningNode.fetchSemanticsNode().boundsInRoot
        assertTrue("slot rows must not overlap vertically", morningBounds.bottom <= eveningBounds.top)

        val answerButtons = composeTestRule.onAllNodes(isAnswerYesButton()).fetchSemanticsNodes()
        assertEquals(ANSWER_BUTTON_COUNT_PER_PRACTICE, answerButtons.size)
    }
}
