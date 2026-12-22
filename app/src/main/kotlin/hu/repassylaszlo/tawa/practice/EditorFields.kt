package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** A form field's label, above the field. */
@Composable
internal fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .padding(bottom = Spacing.sm)
            .clearAndSetSemantics {},
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Puts [label] on the field's own semantics node. */
internal fun Modifier.fieldLabel(label: String): Modifier = semantics { text = AnnotatedString(label) }

/** The hairline between list rows. */
@Composable
internal fun RowDivider() {
    HorizontalDivider()
}

/** The main text of a list row. */
@Composable
internal fun rowTextStyle() = MaterialTheme.typography.bodyLarge

/** One round −/+ button. */
@Composable
internal fun StepperButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(Dimens.Stepper),
        shape = CircleShape,
        contentPadding = PaddingValues(),
    ) {
        Text(text, style = rowTextStyle())
    }
}
