package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.platform.VolumeButtons
import hu.repassylaszlo.tawa.core.ui.platform.hasVolumeButtons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.contrastingInk
import hu.repassylaszlo.tawa.core.ui.theme.practiceFill

private val RING_SIZE = 240.dp
private val RING_STROKE = 14.dp
private const val TRACK_ALPHA = 0.18f

/** How to count: shown while [isOpen], and [onToggle] opens or closes it. */
class CounterHelp(val isOpen: Boolean = false, val onToggle: () -> Unit = {})

/**
 * One mantra on the whole screen: a tap anywhere counts one, and the ring fills with the mala. The volume buttons of a
 * phone count too, without looking at it; for that the screen stays on. [help] says how to count. [dailyGoal] is in
 * malas, as [malaGoal].
 */
@Composable
fun MantraCounterScreen(
    mantra: MantraStats,
    onCount: () -> Unit,
    onBack: () -> Unit,
    help: CounterHelp = CounterHelp(),
    dailyGoal: Int? = null,
) {
    BackHandler(onBack = onBack)
    KeepScreenOn()
    VolumeButtons(onPress = onCount)
    FullMalaVibration(mantra.total)
    val progress = looseSentence(mantra)
    // The mantra's own colour, as on the way here: nothing else has it as a background, and here a tap counts.
    val fill = practiceFill(mantra.colorArgb)
    Scaffold(
        containerColor = fill,
        contentColor = contrastingInk(fill.toArgb()),
        topBar = {
            ScreenTopBar(
                title = { Text(mantra.name) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
                containerColor = Color.Transparent,
                actions = {
                    IconButton(onClick = help.onToggle) {
                        Icon(TawaIcons.Help, stringResource(Str.mantras_counter_help))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .clickable(
                    onClickLabel = stringResource(Str.mantras_count_one),
                    role = Role.Button,
                    onClick = onCount,
                )
                .semantics { stateDescription = progress }
                // A tap that slides must not open the menu.
                .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (help.isOpen) HelpText(onClose = help.onToggle)
            RingAndTotals(mantra, dailyGoal)
        }
    }
}

@Composable
private fun HelpText(onClose: () -> Unit) = Row(
    Modifier.padding(bottom = Spacing.lg),
    verticalAlignment = Alignment.CenterVertically,
) {
    val text = if (hasVolumeButtons) Str.mantras_counter_hint else Str.mantras_counter_hint_tap
    Text(stringResource(text), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = onClose, colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) {
        Text(stringResource(Str.action_dismiss))
    }
}

@Composable
private fun RingAndTotals(mantra: MantraStats, dailyGoal: Int?) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    MalaRing(mantra)
    Text(
        malasTodaySentence(mantra.today, dailyGoal),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Text(
        countTotalSentence(mantra.mantras, mantra.mantraGoal),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun MalaRing(mantra: MantraStats) {
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { mantra.looseMantras.toFloat() / MANTRAS_PER_MALA },
            modifier = Modifier.size(RING_SIZE).clearAndSetSemantics {},
            color = LocalContentColor.current,
            strokeWidth = RING_STROKE,
            trackColor = LocalContentColor.current.copy(alpha = TRACK_ALPHA),
        )
        Text(mantra.looseMantras.toString(), style = MaterialTheme.typography.displayLarge)
    }
}

/** Lets the hand know that a mala is full, so the eyes need not follow the ring. */
@Composable
private fun FullMalaVibration(total: Int) {
    val haptics = LocalHapticFeedback.current
    var known by remember { mutableIntStateOf(total) }
    LaunchedEffect(total) {
        if (total > known) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        known = total
    }
}
