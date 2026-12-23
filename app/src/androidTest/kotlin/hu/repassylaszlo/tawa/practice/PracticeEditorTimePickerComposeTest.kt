package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.deviceUses24HourTime
import hu.repassylaszlo.tawa.core.ui.expectedTimeOnDevice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_TIMEOUT_MS = 5_000L
private const val MINUTES_PER_HOUR = 60

private const val STORED_MINUTE_OF_DAY = 21 * MINUTES_PER_HOUR + 5

private const val PICKED_MINUTE_OF_DAY = 7 * MINUTES_PER_HOUR + 45

/** The AM label of the Material 3 picker. */
private const val MORNING_PERIOD_LABEL = "AM"

@RunWith(AndroidJUnit4::class)
class PracticeEditorTimePickerComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var fixture: PracticeRepositoryTestFixture

    /** How the row renders [STORED_MINUTE_OF_DAY] on this device. */
    private val storedTime = expectedTimeOnDevice(inTwentyFourHour = "21:05", inTwelveHour = "9:05 PM")

    /** How the row renders [PICKED_MINUTE_OF_DAY] on this device. */
    private val pickedTime = expectedTimeOnDevice(inTwentyFourHour = "07:45", inTwelveHour = "7:45 AM")

    /** Material 3 pads the hour field to two digits on a 12-hour clock too. */
    private val storedHourField = expectedTimeOnDevice(inTwentyFourHour = "21", inTwelveHour = "09")
    private val storedMinuteField = "05"
    private val pickedHourField = expectedTimeOnDevice(inTwentyFourHour = "07", inTwelveHour = "07")
    private val pickedMinuteField = "45"

    @Before
    fun setUp() {
        fixture = PracticeRepositoryTestFixture(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun tearDown() = fixture.close()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(resId: Int) = context.getString(resId)

    private fun practiceWithStoredReminder(): Long = runBlocking {
        fixture.practiceRepository.create(
            newPractice("Read before bed"),
            listOf(ReminderSlot(id = 0, practiceId = 0, minuteOfDay = STORED_MINUTE_OF_DAY, enabled = true)),
        )
    }

    private fun openEditor(practiceId: Long, onDone: () -> Unit = {}) {
        val viewModel = fixture.practiceEditorViewModel()
        composeTestRule.setContent {
            PracticeEditorRoute(practiceId = practiceId, onDone = onDone, onBack = {}, viewModel = viewModel)
        }
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(storedTime).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Opens the dialog and switches it to keyboard entry. */
    private fun openPickerInInputMode() {
        composeTestRule.onNodeWithText(storedTime).performClick()
        composeTestRule.onNodeWithTag(REMINDER_TIME_MODE_TOGGLE_TEST_TAG).performClick()
    }

    /** Moves the picker into the morning half of the day, which only exists on a 12-hour device. */
    private fun selectMorningPeriod() {
        if (!deviceUses24HourTime()) {
            composeTestRule.onNodeWithText(MORNING_PERIOD_LABEL).performClick()
        }
    }

    /** Material 3 shows each half of the time twice; `hasSetTextAction` picks the editable one. */
    private fun timeField(value: String) =
        composeTestRule.onNode(hasText(value) and hasSetTextAction())

    @Test
    fun confirmingANewTimeUpdatesTheRowAndPersistsThatMinuteOfDay() {
        var done = false
        val practiceId = practiceWithStoredReminder()
        openEditor(practiceId) { done = true }

        openPickerInInputMode()
        selectMorningPeriod()
        timeField(storedHourField).performTextReplacement(pickedHourField)
        timeField(storedMinuteField).performTextReplacement(pickedMinuteField)
        composeTestRule.onNodeWithText(text(R.string.action_ok)).performClick()

        composeTestRule.onNodeWithText(pickedTime).assertExists()
        composeTestRule.onNodeWithText(text(R.string.practice_editor_save)).performClick()
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { done }
        val persisted = runBlocking { fixture.database.reminderSlotDao().findByPracticeId(practiceId) }.single()
        assertEquals(PICKED_MINUTE_OF_DAY, persisted.minuteOfDay)
    }

    @Test
    fun aReminderTakesASittingLengthOfItsOwn() {
        var done = false
        val practiceId = practiceWithStoredReminder()
        openEditor(practiceId) { done = true }

        val lengthTitle = context.getString(R.string.practice_editor_slot_length_title, storedTime)
        composeTestRule.onNodeWithContentDescription(lengthTitle, substring = true).performScrollTo().performClick()
        composeTestRule.onNode(hasTestTag(PRACTICE_TIMER_SLIDER_TEST_TAG) and hasAnyAncestor(isDialog()))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(12f) }
        composeTestRule.onNodeWithText(text(R.string.action_ok)).performClick()
        composeTestRule.onNodeWithText(text(R.string.practice_editor_save)).performClick()
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { done }

        val slot = runBlocking { fixture.database.reminderSlotDao().findByPracticeId(practiceId) }.single()
        assertEquals(12, slot.timerMinutes)
    }

    @Test
    fun dismissingThePickerLeavesTheStoredTimeUntouched() {
        openEditor(practiceWithStoredReminder())

        openPickerInInputMode()
        timeField(storedHourField).performTextReplacement(pickedHourField)
        composeTestRule.onNodeWithText(text(R.string.action_cancel)).performClick()

        composeTestRule.onNodeWithText(storedTime).assertExists()
        composeTestRule.onNodeWithText(text(R.string.action_ok)).assertDoesNotExist()
    }
}
