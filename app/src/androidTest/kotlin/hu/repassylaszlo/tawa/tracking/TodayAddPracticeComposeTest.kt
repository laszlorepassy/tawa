package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeRepositoryTestFixture
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MORNING_MINUTE = 8 * 60
private const val PRACTICE_NAME = "Stretch"

@RunWith(AndroidJUnit4::class)
class TodayAddPracticeComposeTest {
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
    fun anEmptyTodayShowsTheAddPracticeFabBesideThePresets() {
        runBlocking { viewModel.awaitState("offering the presets") { it.offersPresets } }
        var addPracticeTaps = 0
        composeTestRule.setContent {
            TodayRoute(onManagePractices = {}, onAddPractice = { addPracticeTaps++ }, viewModel = viewModel)
        }

        composeTestRule.onNodeWithTag(TODAY_ADD_PRACTICE_FAB_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(text(PracticePreset.TAWA.titleRes.id)).assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.today_empty)).assertDoesNotExist()

        composeTestRule.onNodeWithTag(TODAY_ADD_PRACTICE_FAB_TEST_TAG).performClick()
        assertTrue("tapping the add-practice FAB must invoke the route's onAddPractice", addPracticeTaps == 1)
    }

    /** The FAB floats in the bottom-right corner, over the list rather than inside it. */
    @Test
    fun theAddPracticeFabSitsInTheBottomRightCornerOverTheList() = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)

        composeTestRule.setContent {
            TodayRoute(onManagePractices = {}, viewModel = viewModel)
        }

        val root = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
        val rowName = composeTestRule.onNodeWithText(PRACTICE_NAME).fetchSemanticsNode().boundsInRoot
        val fab = composeTestRule.onNodeWithTag(TODAY_ADD_PRACTICE_FAB_TEST_TAG)
            .fetchSemanticsNode().boundsInRoot

        assertTrue("the FAB must sit in the right half of the screen", fab.left >= root.center.x)
        assertTrue(
            "the FAB must sit in the bottom quarter of the screen",
            fab.top >= root.top + root.height * BOTTOM_QUARTER,
        )
        assertTrue("the FAB must sit below the practice's name", rowName.bottom <= fab.top)
    }

    private companion object {
        /** Anything below this is at the bottom edge. */
        const val BOTTOM_QUARTER = 0.75f
    }
}
