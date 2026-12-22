package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.practice.PracticePreset
import java.time.Instant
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
    fun aFreeSittingStartsAtFiveMinutes() {
        val started = mutableListOf<Int>()
        composeTestRule.setContent { TimerScreen(null, recordedFor = "TAWA", onStart = { started += it }, onStop = {}) }

        composeTestRule.onNodeWithText("5:00").assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.timer_recorded_for, "TAWA")).assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.timer_start)).performClick()

        assertEquals(listOf(5), started)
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
        composeTestRule.setContent { TimerScreen(running, recordedFor = null, onStart = {}, onStop = { stops++ }) }

        composeTestRule.onNodeWithText("TAWA").assertIsDisplayed()
        composeTestRule.onNodeWithText(text(R.string.timer_stop)).performClick()

        assertEquals(1, stops)
    }

    @Test
    fun theQuestionOffersThePracticesAndNotRecording() {
        val answers = mutableListOf<Long?>()
        val practice: Practice = PracticePreset.TAWA.practices.single().toPractice("TAWA", Instant.EPOCH).copy(id = 7)
        composeTestRule.setContent { SittingQuestionDialog(5, listOf(practice)) { answers += it } }

        composeTestRule.onNodeWithText("TAWA").performClick()
        composeTestRule.onNodeWithText(text(R.string.sitting_question_none)).performClick()

        assertEquals(listOf(7L, null), answers)
    }
}
