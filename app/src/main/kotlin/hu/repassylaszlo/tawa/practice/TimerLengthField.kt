package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import kotlin.math.roundToInt

internal const val PRACTICE_TIMER_SLIDER_TEST_TAG = "practice_timer_slider"

/** The length of the countdown. A slider, because the range is 1 to 90 minutes. */
@Composable
internal fun TimerLengthField(minutes: Int, onMinutesChange: (Int) -> Unit) {
    val label = stringResource(R.string.practice_editor_timer_label)
    val value = stringResource(R.string.minutes_value, minutes)
    Column(modifier = Modifier.padding(top = Spacing.xl)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(label, style = rowTextStyle(), modifier = Modifier.weight(1f))
            Text(value, style = rowTextStyle(), color = MaterialTheme.colorScheme.onSurface)
        }
        Slider(
            value = minutes.toFloat(),
            onValueChange = { onMinutesChange(it.roundToInt()) },
            valueRange = MIN_TIMER_MINUTES.toFloat()..MAX_TIMER_MINUTES.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = label
                    stateDescription = value
                }
                .testTag(PRACTICE_TIMER_SLIDER_TEST_TAG),
        )
    }
}
