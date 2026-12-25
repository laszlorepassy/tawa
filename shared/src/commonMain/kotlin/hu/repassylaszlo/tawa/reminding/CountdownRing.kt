package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private const val MILLIS_PER_MINUTE = 60_000f
private const val FULL_CIRCLE = 360f
private const val TOP = -90f
private val STROKE = 8.dp
private val CHOICE_ICON = 28.dp

/** Of the ring's width: the largest letters with which `59:59` still fits inside, and `3:00:00`. */
private const val LARGEST_TEXT = 0.3f
private const val LARGEST_LONG_TEXT = 0.22f
private const val SHORT_LENGTH = 5
private const val LARGEST_LABEL = 0.1f
private const val LINE_HEIGHT = 1.2f

/** What is left of a sitting of [minutes], from 1 at its start to 0 at its end. */
internal fun countdownFraction(leftMillis: Long, minutes: Int): Float =
    if (minutes <= 0) 0f else (leftMillis / (minutes * MILLIS_PER_MINUTE)).coerceIn(0f, 1f)

/**
 * The time left in a ring that empties with it, [fraction] of it still coloured, over a [label]. Fills its square. With
 * [onChoose] the time is a button to change it by.
 */
@Composable
internal fun CountdownRing(
    fraction: Float,
    text: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    onChoose: (() -> Unit)? = null,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val rest = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(STROKE.toPx(), cap = StrokeCap.Round)
            val diameter = size.minDimension - stroke.width
            val corner = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val square = Size(diameter, diameter)
            drawArc(track, TOP, FULL_CIRCLE, useCenter = false, corner, square, style = stroke)
            // An empty arc would still leave the dot of its round ends.
            if (fraction > 0f) {
                drawArc(rest, TOP, FULL_CIRCLE * fraction, useCenter = false, corner, square, style = stroke)
            }
        }
        val ring = min(maxWidth, maxHeight)
        val choice = if (onChoose == null) {
            Modifier
        } else {
            Modifier
                .clip(MaterialTheme.shapes.large)
                .clickable(onClickLabel = stringResource(Str.timer_length), role = Role.Button, onClick = onChoose)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm)
        }
        Column(choice, horizontalAlignment = Alignment.CenterHorizontally) {
            RingText(text, ring, isTime = fraction > 0f)
            if (label != null) {
                val style = MaterialTheme.typography.bodyLarge
                Text(label, style = style.copy(fontSize = fitting(style, ring * LARGEST_LABEL)), softWrap = false)
            }
            if (onChoose != null) {
                Icon(
                    TawaIcons.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier.size(CHOICE_ICON),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RingText(text: String, ring: Dp, isTime: Boolean) {
    if (isTime) {
        val style = MaterialTheme.typography.displayLarge
        val largest = ring * if (text.length > SHORT_LENGTH) LARGEST_LONG_TEXT else LARGEST_TEXT
        val size = fitting(style, largest)
        // Its own line height grows with the text size of the system, and would push the label out of the ring.
        val fitted = style.copy(fontSize = size, lineHeight = size * LINE_HEIGHT, fontWeight = FontWeight.Light)
        Text(text, style = fitted, softWrap = false)
    } else {
        Text(text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    }
}

/** The letters of [style], but no larger than [largest]. */
@Composable
private fun fitting(style: TextStyle, largest: Dp): TextUnit =
    with(LocalDensity.current) { min(style.fontSize.toDp(), largest).toSp() }
