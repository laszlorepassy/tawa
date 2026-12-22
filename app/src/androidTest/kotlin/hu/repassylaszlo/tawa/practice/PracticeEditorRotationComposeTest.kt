package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.expectedTimeOnDevice
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The hour a new reminder time starts with, and the one typed over it. */
private const val DEFAULT_HOUR = "08"
private const val EDITED_HOUR = "07"

@RunWith(AndroidJUnit4::class)
class PracticeEditorRotationComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    @Test
    fun rotatingTheEditorMidInputKeepsTheEnteredNameVisible() {
        // Outside the content lambda, which a restore runs again: a real rotation keeps the ViewModel too.
        val viewModel = fixture.practiceEditorViewModel()
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            PracticeEditorRoute(practiceId = null, onDone = {}, onBack = {}, viewModel = viewModel)
        }
        composeTestRule.onNodeWithText(text(R.string.practice_editor_name_label)).performTextInput("Read before bed")

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("Read before bed").assertExists()
    }

    @Test
    fun rotatingRestoresFocusToTheFieldThatHadIt() {
        val viewModel = fixture.practiceEditorViewModel()
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            PracticeEditorRoute(practiceId = null, onDone = {}, onBack = {}, viewModel = viewModel)
        }
        composeTestRule.onNodeWithText(text(R.string.practice_editor_notes_label))
            .performTextInput("after the news")

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("after the news").assertIsFocused()
        composeTestRule.onNodeWithText(text(R.string.practice_editor_name_label)).assertIsNotFocused()
    }

    @Test
    fun rotatingWithTheTimePickerOpenKeepsTheDialogAndTheUnconfirmedTime() {
        val viewModel = fixture.practiceEditorViewModel()
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            PracticeEditorRoute(practiceId = null, onDone = {}, onBack = {}, viewModel = viewModel)
        }
        composeTestRule.onNodeWithText(
            ApplicationProvider.getApplicationContext<Context>().getString(R.string.practice_editor_slot_add),
        ).performClick()
        composeTestRule
            .onNodeWithText(expectedTimeOnDevice(inTwentyFourHour = "08:00", inTwelveHour = "8:00 AM"))
            .performClick()
        composeTestRule.onNodeWithTag(REMINDER_TIME_MODE_TOGGLE_TEST_TAG).performClick()
        // Material 3 shows the digits twice; only one of them takes input.
        composeTestRule.onNode(hasText(DEFAULT_HOUR) and hasSetTextAction())
            .performTextReplacement(EDITED_HOUR)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText(text(R.string.action_ok)).assertExists()
        composeTestRule.onNode(hasText(EDITED_HOUR) and hasSetTextAction()).assertExists()
    }
}
