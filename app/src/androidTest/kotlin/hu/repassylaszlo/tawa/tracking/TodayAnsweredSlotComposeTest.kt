package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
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

    private suspend fun seedThreeSlotPractice(name: String = "Stretch"): Long {
        val slots = listOf(
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MIDDAY_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = EVENING_MINUTE, enabled = true),
        )
        val practiceId = fixture.practiceRepository.create(newPractice(name).copy(dailyGoal = 3), slots)
        viewModel.awaitOneRowWithSlots(3)
        return practiceId
    }

    private fun expandRow() {
        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }
        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).performClick()
    }

    private fun answerTime(time: String, from: Int, to: Int) {
        composeTestRule.onNode(timeOf("Stretch", time, from)).performClick()
        composeTestRule.chooseAnswer(to)
    }

    private fun assertMarks(completed: Int, declined: Int) {
        composeTestRule.onAllNodesWithContentDescription(text(R.string.today_slot_completed)).assertCountEquals(completed)
        composeTestRule.onAllNodesWithContentDescription(text(R.string.today_slot_declined)).assertCountEquals(declined)
    }

    @Test
    fun answeringEachTimeLeavesItsSiblingsUntouchedAndAnAnswerCanBeChanged(): Unit = runBlocking {
        val morning = expectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM")
        val midday = expectedTimeOnDevice(inTwentyFourHour = "12:00", inTwelveHour = "12:00 PM")
        val evening = expectedTimeOnDevice(inTwentyFourHour = "20:00", inTwelveHour = "8:00 PM")
        seedThreeSlotPractice()
        expandRow()
        composeTestRule.onAllNodes(anyTimeOf("Stretch")).assertCountEquals(3)
        assertMarks(completed = 0, declined = 0)

        answerTime(morning, from = R.string.today_slot_pending, to = R.string.today_answer_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        assertMarks(completed = 1, declined = 0)

        answerTime(midday, from = R.string.today_slot_pending, to = R.string.today_answer_not_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 1, status = EntryStatus.MISSED)
        assertMarks(completed = 1, declined = 1)

        answerTime(evening, from = R.string.today_slot_pending, to = R.string.today_answer_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 2, status = EntryStatus.COMPLETED)
        assertMarks(completed = 2, declined = 1)

        // Only the first time is changed; the others keep their answer.
        answerTime(morning, from = R.string.today_slot_completed, to = R.string.today_answer_not_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.MISSED)
        assertMarks(completed = 1, declined = 2)
    }

    @Test
    fun aLongPressChangesTheAnswerOfAPracticeWithOneReminderTime(): Unit = runBlocking {
        val morning = ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true)
        fixture.practiceRepository.create(newPractice("Read"), listOf(morning))
        viewModel.awaitOneRowWithSlots(1)

        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }
        assertMarks(completed = 0, declined = 0)
        composeTestRule.answerByHand("Read", R.string.today_answer_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        assertMarks(completed = 1, declined = 0)

        composeTestRule.answerByHand("Read", R.string.today_answer_later_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.SKIPPED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_skipped)).assertExists()
        composeTestRule.onAllNodesWithText(text(R.string.today_answer_not_done_sentence)).assertCountEquals(0)
        assertMarks(completed = 0, declined = 0)
    }

    @Test
    fun aTapOpensThePracticeAndAnswersNothing(): Unit = runBlocking {
        val morning = ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true)
        val id = fixture.practiceRepository.create(newPractice("Read"), listOf(morning))
        viewModel.awaitOneRowWithSlots(1)
        val opened = mutableListOf<Long>()

        composeTestRule.setContent { TodayRoute(onOpenPractice = { opened += it }, viewModel = viewModel) }
        composeTestRule.onNode(rowOf("Read")).performClick()

        composeTestRule.runOnIdle { assertEquals(listOf(id), opened) }
        composeTestRule.onAllNodesWithText(text(R.string.today_answer_done_sentence)).assertCountEquals(0)
        assertEquals(EntryStatus.UNKNOWN, viewModel.uiState.value.rows.single().slots.single().status)
    }
}
