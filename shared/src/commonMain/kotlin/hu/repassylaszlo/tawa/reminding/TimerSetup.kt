package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PageCard
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** Smaller than that of the countdown, to leave room for the rest of the page. */
private val RING_WIDTH = 220.dp

/**
 * The next sitting, set up at [setupKey], which will be [minutes] long: its length in the ring, the icons of its settings, and
 * the button that begins it.
 */
@Composable
fun TimerSetupCard(
    setupKey: String,
    minutes: Int,
    signal: SignalSettings,
    onMinutes: (Int) -> Unit,
    onBegin: () -> Unit,
) {
    var choosingLength by rememberSaveable { mutableStateOf(false) }
    PageCard {
        CountdownRing(
            1f,
            countdownText(minutes),
            Modifier.sizeIn(maxWidth = RING_WIDTH).aspectRatio(1f),
            onChoose = { choosingLength = true },
        )
        TimerQuickSettings(setupKey, signal)
        PrimaryPillButton(stringResource(Str.timer_begin), onClick = onBegin)
    }
    if (choosingLength) TimerLengthSheet(minutes, onMinutes, onClose = { choosingLength = false })
}
