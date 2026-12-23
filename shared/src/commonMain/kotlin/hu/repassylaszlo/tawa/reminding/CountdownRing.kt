package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

private const val MILLIS_PER_MINUTE = 60_000f
private const val FULL_CIRCLE = 360f
private const val TOP = -90f
private val STROKE = 8.dp

/** Of the ring's width: the largest letters with which `90:00` still fits inside. */
private const val LARGEST_TEXT = 0.3f

/** What is left of a sitting of [minutes], from 1 at its start to 0 at its end. */
internal fun countdownFraction(leftMillis: Long, minutes: Int): Float =
    if (minutes <= 0) 0f else (leftMillis / (minutes * MILLIS_PER_MINUTE)).coerceIn(0f, 1f)

/** The time left in a ring that empties with it, [fraction] of it still coloured. Fills its square. */
@Composable
internal fun CountdownRing(fraction: Float, text: String, modifier: Modifier = Modifier) {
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
        RingText(text, min(maxWidth, maxHeight), isTime = fraction > 0f)
    }
}

@Composable
private fun RingText(text: String, ring: Dp, isTime: Boolean) {
    if (isTime) {
        val style = MaterialTheme.typography.displayLarge
        val size = with(LocalDensity.current) { min(style.fontSize.toDp(), ring * LARGEST_TEXT).toSp() }
        Text(text, style = style.copy(fontSize = size, fontWeight = FontWeight.Light), softWrap = false)
    } else {
        Text(text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    }
}
