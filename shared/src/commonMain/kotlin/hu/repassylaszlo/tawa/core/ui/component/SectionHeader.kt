package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The heading of a group of rows, in Today and in Settings alike. [startInset] defaults to the screen margin;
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
