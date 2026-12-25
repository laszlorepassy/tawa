package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The heading of a group of rows in Today. [startInset] defaults to the screen margin;
 * Today passes its own row inset, so the header lines up with its rows.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    startInset: Dp = Spacing.lg,
    endInset: Dp = Spacing.lg,
) {
    Text(
        title,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startInset, end = endInset, top = Spacing.xl, bottom = Spacing.xs),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** The title of a group of settings, twice as large as the small headings, so that it stands out from the rows. */
@Composable
fun SettingsHeader(title: String) {
    Text(
        title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.xl, bottom = Spacing.xs)
            .semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}
