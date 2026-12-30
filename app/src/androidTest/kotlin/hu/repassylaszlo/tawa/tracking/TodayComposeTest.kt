package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import hu.repassylaszlo.tawa.practice.newPractice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val EVENING_MINUTE = 20 * 60

@RunWith(AndroidJUnit4::class)
class TodayComposeTest {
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
    fun aCollapsedMultiSlotRowStillNamesItsDayStatus(): Unit = runBlocking {
        val slots = listOf(
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = MORNING_MINUTE, enabled = true),
            ReminderSlot(id = 0, practiceId = 0, minuteOfDay = EVENING_MINUTE, enabled = true),
        )
        fixture.practiceRepository.create(newPractice("Stretch").copy(dailyGoal = 2), slots)
        viewModel.awaitOneRowWithSlots(2)

        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }

        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).assertExists()
        composeTestRule.onAllNodes(anyTimeOf("Stretch")).assertCountEquals(0)

        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).performClick()
        composeTestRule.onAllNodes(anyTimeOf("Stretch"))[0].performClick()
        composeTestRule.chooseAnswer(R.string.today_answer_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_collapse)).performClick()

        composeTestRule.onNodeWithContentDescription(text(R.string.today_expand)).assertExists()
        composeTestRule.onAllNodes(anyTimeOf("Stretch")).assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_status_partial), substring = true).assertExists()
    }
}
