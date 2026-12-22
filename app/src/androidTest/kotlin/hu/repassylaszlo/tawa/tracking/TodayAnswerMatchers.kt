package hu.repassylaszlo.tawa.tracking

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.test.core.app.ApplicationProvider
import hu.repassylaszlo.tawa.R

private fun answerLabelPrefix(resId: Int): String =
    ApplicationProvider.getApplicationContext<Context>().getString(resId, "").trim()

/** Every row-level "Yes" (✓) answer button, whatever practice it answers. */
internal fun isAnswerYesButton(): SemanticsMatcher =
    hasContentDescription(answerLabelPrefix(R.string.today_answer_yes_a11y), substring = true)

/** Every row-level "No" (✕) answer button, whatever practice it answers. */
internal fun isAnswerNoButton(): SemanticsMatcher =
    hasContentDescription(answerLabelPrefix(R.string.today_answer_no_a11y), substring = true)
