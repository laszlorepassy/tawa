package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 250L
private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60

/** `m:ss`, rounded up so the countdown reads its full length first and never shows 0:00 while running. */
fun countdownText(leftMillis: Long): String {
    val seconds = (leftMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
    return "%d:%02d".format(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

/** The full length of a countdown that has not started. */
fun countdownText(minutes: Int): String = countdownText(minutes * SECONDS_PER_MINUTE * MILLIS_PER_SECOND)

/**
 * The time left until [endAt] (on the `elapsedRealtime` clock) and the button that leaves it: Stop while it
 * runs, Close after.
 */
@Composable
fun Countdown(endAt: Long, onLeave: () -> Unit, modifier: Modifier = Modifier, name: String? = null) {
    var left by remember(endAt) { mutableLongStateOf(millisUntil(endAt)) }
    LaunchedEffect(endAt) {
        while (left > 0) {
            delay(TICK_MILLIS)
            left = millisUntil(endAt)
        }
    }
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxl, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (name != null) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = if (left > 0) countdownText(left) else stringResource(Str.timer_done),
            style = MaterialTheme.typography.displayLarge,
        )
        Button(onClick = onLeave) {
            Text(stringResource(if (left > 0) Str.timer_stop else Str.timer_close))
        }
    }
}

private fun millisUntil(endAt: Long): Long = (endAt - elapsedMillis()).coerceAtLeast(0L)
