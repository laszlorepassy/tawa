package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val PRACTICE_NAME = "Journal"

/** The one-line row on Today: it meets the 48dp touch-target floor. */
@RunWith(AndroidJUnit4::class)
class TodayOneLineRowComposeTest {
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

    @Test
    fun theRowMeetsTheMinimumTouchTargetBeforeAndAfterAnAnswer(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)
        composeTestRule.setContent { TodayRoute(viewModel = viewModel) }

        assertTouchTarget()

        composeTestRule.answerByHand(PRACTICE_NAME, R.string.today_answer_done_sentence)
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)
        assertTouchTarget()
    }

    private fun assertTouchTarget() {
        val minimumPx = with(composeTestRule.density) { Dimens.MinTouchTarget.toPx() }
        val height = composeTestRule.onNode(rowOf(PRACTICE_NAME)).fetchSemanticsNode().boundsInRoot.height
        assertTrue("the row is only ${height}px tall, below ${minimumPx}px", height >= minimumPx)
    }
}
