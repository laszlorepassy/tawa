package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.practice.PracticePreset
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

    private fun open(item: Int) {
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_list_more_options)).performClick()
        composeTestRule.onNodeWithText(text(item)).performClick()
    }

    @Test
    fun anEmptyTodayOffersThePresetsAndSaysWhereToAddAnother() {
        runBlocking { viewModel.awaitState("offering the presets") { it.offersPresets } }
        var addPracticeTaps = 0
        composeTestRule.setContent {
            TodayRoute(onManagePractices = {}, onAddPractice = { addPracticeTaps++ }, viewModel = viewModel)
        }

        composeTestRule.onNodeWithText(text(PracticePreset.TAWA.titleRes.id)).assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.today_empty)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.today_add_hint)).performScrollTo().assertIsDisplayed()

        open(R.string.today_add_practice)
        assertEquals(1, addPracticeTaps)
    }

    @Test
    fun theThreeDotsLeadToANewPracticeAndToThePresets() = runBlocking {
        fixture.seedPracticeWithEnabledSlot(name = PRACTICE_NAME, minuteOfDay = MORNING_MINUTE)
        viewModel.awaitRows(1)
        val opened = mutableListOf<String>()
        composeTestRule.setContent {
            TodayRoute(
                onManagePractices = {},
                onAddPractice = { opened += "new" },
                onOpenPresets = { opened += "presets" },
                viewModel = viewModel,
            )
        }

        open(R.string.today_add_practice)
        open(R.string.presets_title)
        assertEquals(listOf("new", "presets"), opened)
        // It is only for an empty list.
        composeTestRule.onNodeWithText(text(R.string.today_add_hint)).assertDoesNotExist()
    }
}
