package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

private val BAR_WIDTH = 4.dp

/**
 * A bar at the end of what scrolls by [scroll], there all the time while not everything fits. Goes before the
 * `verticalScroll`; the content keeps its own distance from it.
 */
@Composable
fun Modifier.scrollbar(scroll: ScrollState): Modifier {
    val track = MaterialTheme.colorScheme.outlineVariant
    val thumb = MaterialTheme.colorScheme.onSurfaceVariant
    return drawWithContent {
        drawContent()
        val hidden = scroll.maxValue
        // Not measured yet is the largest number.
        if (hidden == 0 || hidden == Int.MAX_VALUE) return@drawWithContent
        val whole = size.height + hidden
        val width = BAR_WIDTH.toPx()
        val left = size.width - width
        val round = CornerRadius(width / 2)
        drawRoundRect(track, Offset(left, 0f), Size(width, size.height), round)
        val top = scroll.value / whole * size.height
        drawRoundRect(thumb, Offset(left, top), Size(width, size.height / whole * size.height), round)
    }
}
