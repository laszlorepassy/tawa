package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.expectedTimeOnDevice
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.practice.newPractice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val MIDDAY_MINUTE = 12 * 60
private const val EVENING_MINUTE = 20 * 60

@RunWith(AndroidJUnit4::class)
class TodayAnsweredSlotComposeTest {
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

    private fun changeDescription(practiceName: String, answeredStatusText: String) =
        ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.today_slot_change_a11y, practiceName, answeredStatusText)

    private suspend fun seedThreeSlotPractice(name: String = "Stretch"): Long {
        val slots = listOf(
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MIDDAY_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = EVENING_MINUTE, enabled = true),
        )
        val practiceId = fixture.practiceRepository.create(newPractice(name), slots)
        viewModel.awaitOneRowWithSlots(3)
        return practiceId
    }

    private fun expandRow() {
        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }
        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).performClick()
    }

    @Test
    fun answeringEachSlotCollapsesItLeavesSiblingsUntouchedAndReopeningReAnswersOnlyThatSlot(): Unit = runBlocking {
        seedThreeSlotPractice()
        expandRow()

        assertEquals(3, composeTestRule.onAllNodes(isAnswerYesButton()).fetchSemanticsNodes().size)

        composeTestRule.onAllNodes(isAnswerYesButton())[0].performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()
        assertEquals(2, composeTestRule.onAllNodes(isAnswerYesButton()).fetchSemanticsNodes().size)

        composeTestRule.onAllNodes(isAnswerNoButton())[0].performClick()
        viewModel.awaitSlotStatus(slotIndex = 1, status = EntryStatus.MISSED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_declined)).assertExists()
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()

        composeTestRule.onAllNodes(isAnswerYesButton())[0].performClick()
        viewModel.awaitSlotStatus(slotIndex = 2, status = EntryStatus.COMPLETED)
        composeTestRule.onAllNodes(isAnswerYesButton()).assertCountEquals(0)
        composeTestRule.onAllNodes(isAnswerNoButton()).assertCountEquals(0)
        assertEquals(2, composeTestRule.onAllNodesWithContentDescription(text(R.string.today_slot_completed)).fetchSemanticsNodes().size)

        // Only the first time is reopened; the others keep their answer.
        val morning = expectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM")
        composeTestRule.onNodeWithContentDescription(
            changeDescription("Stretch", "$morning ${text(R.string.today_slot_completed)}"),
        ).performClick()
        composeTestRule.onNodeWithText(text(R.string.today_answer_no)).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.MISSED)

        assertEquals(2, composeTestRule.onAllNodesWithContentDescription(text(R.string.today_slot_declined)).fetchSemanticsNodes().size)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()
        composeTestRule.onAllNodes(isAnswerYesButton()).assertCountEquals(0)
        composeTestRule.onAllNodes(isAnswerNoButton()).assertCountEquals(0)
    }

    @Test
    fun aPracticeWithOneReminderTimeReopensAndRecollapsesIt(): Unit = runBlocking {
        val morning = ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true)
        fixture.practiceRepository.create(newPractice("Read"), listOf(morning))
        viewModel.awaitOneRowWithSlots(1)

        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }
        composeTestRule.onNode(isAnswerYesButton()).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()
        composeTestRule.onAllNodes(isAnswerYesButton()).assertCountEquals(0)

        composeTestRule.onNodeWithContentDescription(
            changeDescription("Read", text(R.string.today_slot_completed)),
        ).performClick()
        composeTestRule.onNodeWithText(text(R.string.today_answer_no)).assertExists()

        composeTestRule.onNodeWithText(text(R.string.today_slot_skipped)).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.SKIPPED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_skipped)).assertExists()
        composeTestRule.onAllNodesWithText(text(R.string.today_answer_no)).assertCountEquals(0)
        composeTestRule.onAllNodes(isAnswerNoButton()).assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription(
            changeDescription("Read", text(R.string.today_slot_skipped)),
        ).assertExists()
    }
}
