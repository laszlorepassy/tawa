package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val PRACTICE_NAME = "Journal"

@RunWith(AndroidJUnit4::class)
class TodayClearAnswerComposeTest {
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

    @Test
    fun theChangeDialogOffersNotAnsweredOnTodayAndClearingReturnsTheSlotToPending(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)

        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }
        composeTestRule.onNode(isAnswerYesButton()).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()

        composeTestRule.onNodeWithContentDescription(
            changeDescription(PRACTICE_NAME, text(R.string.today_slot_completed)),
        ).performClick()
        composeTestRule.onNodeWithText(text(R.string.today_answer_yes)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.today_answer_no)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.today_slot_skipped)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.today_answer_not_answered)).performClick()

        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.UNKNOWN)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertDoesNotExist()
        composeTestRule.onNode(isAnswerYesButton()).assertExists()
        composeTestRule.onNode(isAnswerNoButton()).assertExists()

        composeTestRule.onNode(isAnswerNoButton()).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.MISSED)
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_declined)).assertExists()

        val today = fixture.timeProvider.today().toString()
        val practiceId = viewModel.uiState.value.rows.single().practiceId
        val entries = fixture.database.entryDao().findByPracticeAndDate(practiceId, today)
        assertEquals(1, entries.size)
        assertEquals(EntryStatus.MISSED.name, entries.single().status)
    }
}
