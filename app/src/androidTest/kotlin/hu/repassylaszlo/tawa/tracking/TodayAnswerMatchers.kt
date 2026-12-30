package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import hu.repassylaszlo.tawa.R

private fun text(resId: Int, vararg args: Any): String =
    ApplicationProvider.getApplicationContext<Context>().getString(resId, *args)

/** The row of [practice] on Today. */
internal fun rowOf(practice: String): SemanticsMatcher = hasText(practice) and hasClickAction()

/** The line of one reminder time of an opened practice; [status] is the word for its answer. */
internal fun timeOf(practice: String, time: String, status: Int): SemanticsMatcher =
    hasContentDescription(text(R.string.today_slot_change_a11y, practice, "$time ${text(status)}"))

/** Every such line of [practice], whatever its answer is. */
internal fun anyTimeOf(practice: String): SemanticsMatcher =
    hasContentDescription(text(R.string.today_slot_change_a11y, practice, "").trim(), substring = true)

/** Chooses [answer] in the dialog that a long press on the row of [practice] opens. */
internal fun ComposeContentTestRule.answerByHand(practice: String, answer: Int) {
    onNode(rowOf(practice)).performTouchInput { longClick() }
    chooseAnswer(answer)
}

/** Chooses [answer] in the open dialog, and leaves out the note that is asked for after a "done". */
internal fun ComposeContentTestRule.chooseAnswer(answer: Int) {
    onNodeWithText(text(answer)).performClick()
    if (answer == R.string.today_answer_done_sentence) onNodeWithText(text(R.string.practice_note_skip)).performClick()
}
