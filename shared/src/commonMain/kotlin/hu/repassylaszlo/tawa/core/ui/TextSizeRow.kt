package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The [content] with the text in the size the user picked; only the text changes, the rest keeps its size. Android does
 * not use it: there the Activity's own configuration carries the size, so that its dialogs have it too.
 */
@Composable
fun ScaledText(percent: Int, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scaled = Density(density.density, TextSize.fontScale(density.fontScale, percent))
    CompositionLocalProvider(LocalDensity provides scaled, content = content)
}

/** The size of the text, with a button for a step down and one for a step up. */
@Composable
fun TextSizeRow(percent: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.SettingsRow)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Str.settings_text_size),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "$percent%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StepButton("A\u2212", stringResource(Str.settings_text_smaller), percent, TextSize.smaller(percent), onSelect)
        StepButton("A+", stringResource(Str.settings_text_larger), percent, TextSize.larger(percent), onSelect)
    }
    SettingsRowDivider()
}

@Composable
private fun StepButton(label: String, description: String, now: Int, next: Int, onSelect: (Int) -> Unit) {
    TextButton(
        onClick = { onSelect(next) },
        enabled = next != now,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}
