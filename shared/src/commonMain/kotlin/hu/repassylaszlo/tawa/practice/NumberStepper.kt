package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** A reusable +/- stepper, bounded by [range]. */
@Composable
fun NumberStepper(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = Dimens.SettingsRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = rowTextStyle(), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        StepperButton(
            text = stringResource(Str.practice_editor_decrement),
            enabled = value > range.first,
            onClick = { onValueChange(value - 1) },
        )
        Text(
            value.toString(),
            style = rowTextStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = Spacing.md),
        )
        StepperButton(
            text = stringResource(Str.practice_editor_increment),
            enabled = value < range.last,
            onClick = { onValueChange(value + 1) },
        )
    }
}
