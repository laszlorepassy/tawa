package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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

/** The one-line row on Today: its controls meet the 48dp touch-target floor. */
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

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun changeDescription(practiceName: String, answeredStatusText: String) =
        ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.today_slot_change_a11y, practiceName, answeredStatusText)

    @Test
    fun everyInteractiveElementInTheRowMeetsTheMinimumTouchTarget(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)
        composeTestRule.setContent { TodayRoute(onManagePractices = {}, viewModel = viewModel) }

        val minimumPx = with(composeTestRule.density) { Dimens.MinTouchTarget.toPx() }
        val yes = composeTestRule.onNode(isAnswerYesButton()).fetchSemanticsNode()
        val no = composeTestRule.onNode(isAnswerNoButton()).fetchSemanticsNode()
        listOf(yes, no).map { it.touchBoundsInRoot }.forEach { bounds ->
            assertTrue(
                "an answer button's hit box is ${bounds.width}x${bounds.height}px, below ${minimumPx}px",
                bounds.width >= minimumPx && bounds.height >= minimumPx,
            )
        }
        val distance = yes.boundsInRoot.center.x - no.boundsInRoot.center.x
        assertTrue("the answer buttons are ${distance}px apart, below ${minimumPx}px", distance >= minimumPx)

        composeTestRule.onNode(isAnswerYesButton()).performClick()
        viewModel.awaitSlotStatus(slotIndex = 0, status = EntryStatus.COMPLETED)

        val rowBounds = composeTestRule.onNodeWithContentDescription(
            changeDescription(PRACTICE_NAME, text(R.string.today_slot_completed)),
        ).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "the answered row's own tap target is only ${rowBounds.height}px tall, below ${minimumPx}px",
            rowBounds.height >= minimumPx,
        )
    }
}
