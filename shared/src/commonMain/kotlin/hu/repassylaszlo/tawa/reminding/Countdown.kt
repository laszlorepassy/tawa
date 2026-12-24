package hu.repassylaszlo.tawa.reminding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 250L
private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60
internal val RING_SIZE = 280.dp

/** Under this height the name, the ring and the button do not fit below each other. */
private val LOW_SCREEN = 400.dp

/** Under this height the opening text takes the place of the name, or the ring would be too small. */
private val SMALL_SCREEN = 560.dp

/** The most of the height the opening text may take, below the ring or beside it; a longer one can be scrolled. */
private const val OPENING_SHARE = 0.3f
private const val OPENING_SHARE_BESIDE = 0.4f
private val WORDS_WIDTH = 420.dp

/**
 * `m:ss`, from an hour on `h:mm:ss`, rounded up so the countdown reads its full length first and never shows 0:00
 * while running.
 */
fun countdownText(leftMillis: Long): String = clockText((leftMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND)

internal fun clockText(seconds: Long): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    val rest = seconds % SECONDS_PER_MINUTE
    return when (hours) {
        0L -> "%d:%02d".format(minutes, rest)
        else -> "%d:%02d:%02d".format(hours, minutes % MINUTES_PER_HOUR, rest)
    }
}

/** What is left of the preparation before a sitting of [minutes]; `null` once that has begun. */
internal fun preparationLeft(leftMillis: Long, minutes: Int): Long? {
    val before = leftMillis - minutes * SECONDS_PER_MINUTE * MILLIS_PER_SECOND
    // Anything longer is a clock that was set back.
    return before.takeIf { minutes > 0 && it in 1..PREPARATION_SECONDS.max() * MILLIS_PER_SECOND }
}

/** The full length of a countdown that has not started. */
fun countdownText(minutes: Int): String = countdownText(minutes * SECONDS_PER_MINUTE * MILLIS_PER_SECOND)

/**
 * The time left until [endAt] (on the `elapsedRealtime` clock) in a ring that empties over the [minutes] of the
 * sitting, and the button that leaves it: Stop while it runs, Close after. On a low, wide screen they are side by side.
 * Until the preparation is over, the full ring counts that down. The [opening] text fades away when its time is over.
 */
@Suppress("LongParameterList")
@Composable
fun Countdown(
    endAt: Long,
    minutes: Int,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    name: String? = null,
    opening: OpeningWords? = null,
) {
    var left by remember(endAt) { mutableLongStateOf(millisUntil(endAt)) }
    LaunchedEffect(endAt) {
        while (left > 0) {
            delay(TICK_MILLIS)
            left = millisUntil(endAt)
        }
    }
    val preparation = preparationLeft(left, minutes)
    val text = if (left > 0) countdownText(preparation ?: left) else stringResource(Str.timer_done)
    val label = if (preparation == null) null else stringResource(Str.timer_preparation)
    val isOpening = opening != null && left > 0 && endAt - left < opening.until
    val fraction = countdownFraction(left, minutes)
    val leave = stringResource(if (left > 0) Str.timer_stop else Str.timer_close)
    val ring = Modifier.sizeIn(maxWidth = RING_SIZE, maxHeight = RING_SIZE).aspectRatio(1f)
    BoxWithConstraints(modifier.fillMaxSize().padding(Spacing.lg), contentAlignment = Alignment.Center) {
        val height = maxHeight
        if (height < LOW_SCREEN && maxWidth > height) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxl),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CountdownRing(fraction, text, Modifier.weight(1f, fill = false).then(ring), label)
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SittingName(name)
                    Opening(opening, isOpening, height * OPENING_SHARE_BESIDE)
                    Button(onClick = onLeave) { Text(leave) }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!isOpening || height >= SMALL_SCREEN) SittingName(name)
                CountdownRing(fraction, text, Modifier.weight(1f, fill = false).then(ring), label)
                Opening(opening, isOpening, height * OPENING_SHARE)
                Button(onClick = onLeave) { Text(leave) }
            }
        }
    }
}

@Composable
private fun SittingName(name: String?) {
    if (name == null) return
    Text(
        text = name,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Opening(opening: OpeningWords?, isShown: Boolean, maxHeight: Dp) {
    AnimatedVisibility(isShown, enter = fadeIn(), exit = fadeOut() + shrinkVertically()) {
        SittingWordsText(
            opening?.text.orEmpty(),
            Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
        )
    }
}

/** The text a sitting begins or ends with. */
@Composable
internal fun SittingWordsText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.widthIn(max = WORDS_WIDTH),
        style = MaterialTheme.typography.bodyLarge,
        fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

private fun millisUntil(endAt: Long): Long = (endAt - elapsedMillis()).coerceAtLeast(0L)
