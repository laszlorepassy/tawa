@file:OptIn(ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private const val OFF_ALPHA = 0.55f
private val STROKE = 1.8.dp

private fun ContentDrawScope.struck(colour: Color) {
    drawContent()
    val inset = STROKE.toPx()
    drawLine(
        colour,
        start = Offset(inset, inset),
        end = Offset(size.width - inset, size.height - inset),
        strokeWidth = STROKE.toPx(),
        cap = StrokeCap.Round,
    )
}

/**
 * A button with only an [icon]. Its [label] is shown under the mouse and after a long press, and read out. [isOff]
 * strikes it through.
 */
@Composable
fun HintedIconButton(icon: ImageVector, label: String, isOff: Boolean = false, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick) {
            val colour = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isOff) OFF_ALPHA else 1f)
            Icon(
                icon,
                contentDescription = label,
                modifier = if (isOff) Modifier.drawWithContent { struck(colour) } else Modifier,
                tint = colour,
            )
        }
    }
}
