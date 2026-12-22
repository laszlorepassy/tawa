package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.ui.expectedTimeOnDevice
import hu.repassylaszlo.tawa.core.ui.unexpectedTimeOnDevice
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60

private const val PHONE_WIDTH_DP = 360
private const val PHONE_HEIGHT_DP = 800

/** Long enough to crowd the buttons on a narrow phone. */
private const val LONG_PRACTICE_NAME = "Do mobility exercises within the first hour after waking up today"

@RunWith(AndroidJUnit4::class)
class TodaySlotRowComposeTest {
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
    fun theAnswerButtonsStayOnScreenNextToALongPracticeNameOnAPhone(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = LONG_PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)

        setPhoneSizedContent()

        composeTestRule.onNode(isAnswerYesButton()).assertIsDisplayed()
        composeTestRule.onNode(isAnswerNoButton()).assertIsDisplayed()

        val no = composeTestRule.onNode(isAnswerNoButton()).fetchSemanticsNode().boundsInRoot
        assertTrue(
            "the answer buttons ran past the right edge of a ${PHONE_WIDTH_DP}dp screen",
            no.right <= composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot.right,
        )
    }

    @Test
    fun theSlotTimeIsTheSubtitleOfAPendingSingleSlotPractice(): Unit = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = LONG_PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)

        setPhoneSizedContent()

        composeTestRule.onNode(isAnswerYesButton()).assertIsDisplayed()
        composeTestRule
            .onNodeWithText(expectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM"))
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithText(unexpectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM"), substring = true)
            .assertDoesNotExist()
    }

    private fun setPhoneSizedContent() {
        composeTestRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.WindowSize(DpSize(PHONE_WIDTH_DP.dp, PHONE_HEIGHT_DP.dp)),
            ) {
                TodayRoute(onManagePractices = {}, viewModel = viewModel)
            }
        }
    }
}
