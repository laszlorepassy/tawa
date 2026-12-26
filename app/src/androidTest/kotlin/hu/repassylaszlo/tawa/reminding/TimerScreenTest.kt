package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticePreset
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimerScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(resId: Int) = context.getString(resId)

    @Test
    fun theSittingOfAPracticeStartsWithItsLength() {
        var starts = 0
        val practice = PracticePreset.TAWA.practice.toPractice("TAWA", Instant.fromEpochSeconds(0))
        composeTestRule.setContent {
            WithSittingSettings {
                TimerSetupCard(
                    practice.setupKey, minutes = 20, SignalSettings({ null }, {}), onMinutes = {}, onBegin = { starts++ },
                )
            }
        }

        composeTestRule.onNodeWithText("20:00").assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.timer_begin)).performClick()

        assertEquals(1, starts)
    }

    @Test
    fun aRunningSittingShowsItsPracticeAndCanBeStopped() {
        var stops = 0
        val running = Sitting(
            endAt = SystemClock.elapsedRealtime() + 300_000,
            boot = 0,
            minutes = 5,
            date = "2026-09-01",
            startMinute = 800,
            name = "TAWA",
        )
        composeTestRule.setContent { TimerScreen(running, null, TimerActions(onStop = { stops++ })) }

        composeTestRule.onNodeWithText("TAWA").assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.timer_stop)).performClick()

        assertEquals(1, stops)
    }

    @Test
    fun anEndedSittingSaysSoAndKeepsWhatIsTypedEvenIfClosedAtOnce() {
        val notes = mutableListOf<String>()
        var outcome by mutableStateOf<SittingOutcome?>(SittingOutcome(1, "TAWA", "2026-09-01", slotId = 3, minutes = 5))
        val actions = TimerActions(onNote = { _, note -> notes += note }, onClose = { outcome = null })
        composeTestRule.setContent { TimerScreen(null, outcome, actions) }

        composeTestRule.onNodeWithContentDescription(text(R.string.sitting_done)).assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Calm")
        composeTestRule.onNodeWithText(text(R.string.timer_close)).performClick()

        assertEquals(null, outcome)
        // The note is kept as its field goes away, which is at the next frame.
        composeTestRule.waitForIdle()
        assertEquals("Calm", notes.last())
    }

    @Test
    fun theQuestionOffersThePracticesAndNotRecording() {
        val answers = mutableListOf<Long?>()
        val practice: Practice = PracticePreset.TAWA.practice.toPractice("TAWA", Instant.fromEpochSeconds(0)).copy(id = 7)
        composeTestRule.setContent { SittingQuestionDialog(5, listOf(practice)) { answers += it } }

        composeTestRule.onNodeWithText("TAWA").performClick()
        composeTestRule.onNodeWithText(text(R.string.sitting_question_none)).performClick()

        assertEquals(listOf(7L, null), answers)
    }
}
