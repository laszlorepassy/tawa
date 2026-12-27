package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

/** Above an open text. */
private val READING_RING_SIZE = 120.dp
private val SMALLEST_RING_SIZE = 72.dp

/** Under this height the smallest ring leaves room for an open text. */
private val SHORT_SCREEN = 480.dp

/** Under this height the name, the ring and the button do not fit below each other. */
private val LOW_SCREEN = 400.dp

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
        0L -> "$minutes:${rest.twoDigits()}"
        else -> "$hours:${(minutes % MINUTES_PER_HOUR).twoDigits()}:${rest.twoDigits()}"
    }
}

/** The full length of a countdown that has not started. */
fun countdownText(minutes: Int): String = countdownText(minutes * SECONDS_PER_MINUTE * MILLIS_PER_SECOND)

/**
 * The time left until [endAt] (on the `elapsedRealtime` clock) in a ring that empties over the [minutes] of the
 * sitting, the texts of [reading], and the button that leaves it: Stop while it runs, Close after. An open text takes
 * the room of the ring, which gets small. The dedication opens by itself in the last minute. On a low, wide screen the
 * ring is beside the others.
 */
@Suppress("LongParameterList")
@Composable
fun Countdown(
    endAt: Long,
    minutes: Int,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    name: String? = null,
    reading: SittingReading = SittingReading(),
) {
    var left by remember(endAt) { mutableLongStateOf(millisUntil(endAt)) }
    LaunchedEffect(endAt) {
        while (left > 0) {
            delay(TICK_MILLIS)
            left = millisUntil(endAt)
        }
    }
    var isDedicationShown by rememberSaveable(endAt) { mutableStateOf(false) }
    val isDedicationDue = reading.isDedicationDue(left, minutes)
    LaunchedEffect(isDedicationDue) {
        // Once: closed by hand, it stays closed.
        if (isDedicationDue && !isDedicationShown) {
            isDedicationShown = true
            reading.onOpen(SittingText.DEDICATION)
        }
    }
    val texts = reading.texts
    val open = reading.open?.takeIf { text -> texts.any { it.first == text } }
    val ring: @Composable (Modifier) -> Unit = { size ->
        val time = if (left > 0) countdownText(left) else stringResource(Str.timer_done)
        CountdownRing(countdownFraction(left, minutes), time, size.aspectRatio(1f))
    }
    val links: @Composable ColumnScope.() -> Unit = { SittingTexts(texts, open, reading.onOpen) }
    val leave: @Composable () -> Unit = {
        Button(onClick = onLeave) { Text(stringResource(if (left > 0) Str.timer_stop else Str.timer_close)) }
    }
    BoxWithConstraints(modifier.fillMaxSize().padding(Spacing.lg), contentAlignment = Alignment.Center) {
        if (maxHeight < LOW_SCREEN && maxWidth > maxHeight) {
            BesideRing(name, open != null, ring, links, leave)
        } else {
            val readingRing = if (maxHeight < SHORT_SCREEN) SMALLEST_RING_SIZE else READING_RING_SIZE
            BelowRing(name, readingRing.takeIf { open != null }, ring, links, leave)
        }
    }
}

@Composable
private fun BesideRing(
    name: String?,
    isReading: Boolean,
    ring: @Composable (Modifier) -> Unit,
    links: @Composable ColumnScope.() -> Unit,
    leave: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xxl), verticalAlignment = Alignment.CenterVertically) {
        ring(Modifier.weight(1f, fill = false).sizeIn(maxWidth = RING_SIZE, maxHeight = RING_SIZE))
        Column(
            // An open text scrolls by itself, so that the button stays in sight.
            modifier = Modifier.weight(1f, fill = false)
                .then(if (isReading) Modifier else Modifier.verticalScroll(rememberScrollState())),
            verticalArrangement = Arrangement.spacedBy(if (isReading) Spacing.xs else Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SittingName(name, maxLines = if (isReading) 1 else Int.MAX_VALUE)
            links()
            leave()
        }
    }
}

@Composable
private fun BelowRing(
    name: String?,
    /** The size of the ring above an open text; `null` if none is open. */
    readingRing: Dp?,
    ring: @Composable (Modifier) -> Unit,
    links: @Composable ColumnScope.() -> Unit,
    leave: @Composable () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(if (readingRing != null) Spacing.sm else Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SittingName(name, maxLines = if (readingRing != null) 1 else Int.MAX_VALUE)
        if (readingRing != null) {
            ring(Modifier.size(readingRing))
        } else {
            ring(Modifier.weight(1f, fill = false).sizeIn(maxWidth = RING_SIZE, maxHeight = RING_SIZE))
        }
        links()
        leave()
    }
}

@Composable
internal fun SittingName(name: String?, maxLines: Int = Int.MAX_VALUE) {
    if (name == null) return
    Text(
        text = name,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The text a sitting begins or ends with. */
@Composable
internal fun SittingWordsText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    Text(
        text = text,
        modifier = modifier.widthIn(max = WORDS_WIDTH),
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
}

private fun millisUntil(endAt: Long): Long = (endAt - elapsedMillis()).coerceAtLeast(0L)

private fun Long.twoDigits(): String = toString().padStart(2, '0')
