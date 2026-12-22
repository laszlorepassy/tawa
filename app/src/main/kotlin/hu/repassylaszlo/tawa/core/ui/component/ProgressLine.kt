package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.core.ui.theme.Dimens

/**
 * A thin line, [fraction] of it filled. Its value is exposed as progress-bar semantics, so TalkBack reads it
 * as progress rather than skipping a box.
 */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    val clamped = fraction.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(Dimens.ProgressBar / 2)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.ProgressBar)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) }
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape),
    ) {
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary, shape),
        )
    }
}
