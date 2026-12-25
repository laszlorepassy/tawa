package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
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
private const val PRACTICE_NAME = "Stretch"
private const val ENTRY_SOURCE_IN_APP = "IN_APP"

@RunWith(AndroidJUnit4::class)
class TodayPastDayComposeTest {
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

    private suspend fun writePastEntry(practiceId: Long, slotId: Long, date: String, status: EntryStatus) {
        fixture.database.entryDao().upsert(
            EntryEntity(
                practiceId = practiceId,
                date = date,
                slotId = slotId,
                status = status.name,
                value = null,
                answeredAt = fixture.timeProvider.now().toString(),
                source = ENTRY_SOURCE_IN_APP,
            ),
        )
    }

    private fun goToPreviousDay() {
        composeTestRule.onNodeWithContentDescription(text(R.string.today_previous_day)).performClick()
    }

    private fun goToToday() {
        composeTestRule.onNode(hasText(text(R.string.today_back_to_today)) and hasClickAction()).performClick()
    }

    @Test
    fun navigatingToAPastMissedSlotShowsMissedAndCorrectingItWritesThePastDate(): Unit = runBlocking {
        val seeded = fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)
        val pastDate = fixture.timeProvider.today().minusDays(1)
        writePastEntry(seeded.practiceId, seeded.slotId, pastDate.toString(), EntryStatus.MISSED)

        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }
        goToPreviousDay()
        viewModel.awaitState("slot 0 missed on $pastDate") { state ->
            state.date == pastDate && state.rows.singleOrNull()?.slots?.getOrNull(0)?.status == EntryStatus.MISSED
        }

        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_declined)).assertExists()
        composeTestRule.onNodeWithContentDescription(
            changeDescription(PRACTICE_NAME, text(R.string.today_slot_declined)),
        ).performClick()
        // "Not answered" is for today only: a past day has no pending reminder to go back to.
        composeTestRule.onNodeWithText(text(R.string.today_slot_skipped)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.today_answer_not_answered)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.today_answer_yes)).performClick()
        viewModel.awaitState("slot 0 completed on $pastDate") { state ->
            state.date == pastDate && state.rows.singleOrNull()?.slots?.getOrNull(0)?.status == EntryStatus.COMPLETED
        }
        composeTestRule.onNodeWithContentDescription(text(R.string.today_slot_completed)).assertExists()

        val pastEntry = fixture.database.entryDao().findByPracticeAndDate(seeded.practiceId, pastDate.toString()).single()
        assertEquals(EntryStatus.COMPLETED.name, pastEntry.status)
        val today = fixture.timeProvider.today().toString()
        assertEquals(
            "correcting a past slot must not also write today's entry",
            0,
            fixture.database.entryDao().findByPracticeAndDate(seeded.practiceId, today).size,
        )
    }

    @Test
    fun addPracticeAffordanceIsAbsentOnAPastDayAndReturnsAfterToday(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)

        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).assertIsDisplayed()

        goToPreviousDay()
        viewModel.awaitState("viewing a past day") { it.isPastDay }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).assertDoesNotExist()

        goToToday()
        viewModel.awaitState("back at the live edge") { !it.isPastDay }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).assertIsDisplayed()
    }

    @Test
    fun anEmptyPastDayShowsThePastEmptyTextAndNoWayToAdd(): Unit = runBlocking {
        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).assertIsDisplayed()

        goToPreviousDay()
        viewModel.awaitState("viewing an empty past day") { it.isPastDay }

        composeTestRule.onNodeWithText(text(R.string.today_empty_past)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).assertDoesNotExist()
    }

}
