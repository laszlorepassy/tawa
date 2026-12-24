package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.KeepScreenOn
import hu.repassylaszlo.tawa.core.ui.platform.VolumeButtons
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

private val RING_SIZE = 240.dp
private val RING_STROKE = 14.dp

/**
 * One mantra on the whole screen: a tap anywhere counts one, and the ring fills with the mala. The volume buttons of a
 * phone count too, without looking at it; for that the screen stays on.
 */
@Composable
fun MantraCounterScreen(
    mantra: MantraStats,
    onCount: () -> Unit,
    onStepBack: () -> Unit,
    onOpenDays: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    KeepScreenOn()
    VolumeButtons(onPress = onCount)
    FullMalaVibration(mantra.total)
    val progress = "${mantra.looseMantras} / $MANTRAS_PER_MALA"
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(mantra.name) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
                actions = {
                    IconButton(onClick = onOpenDays) {
                        Icon(TawaIcons.Bars, contentDescription = stringResource(Str.mantras_days))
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
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Holds the ring in the middle, between the top and the undo button.
            Spacer(Modifier)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                MalaRing(mantra)
                val total = rememberNumberFormat().format(mantra.total)
                Text(
                    pluralStringResource(Plural.mantras_malas, mantra.total, total),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Detail(stringResource(Str.mantras_today, mantra.today))
                MantraGoal(mantra)
            }
            OutlinedButton(onClick = onStepBack, enabled = mantra.canStepBack) {
                Text(stringResource(Str.mantras_undo))
            }
        }
    }
}

@Composable
private fun MalaRing(mantra: MantraStats) {
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { mantra.looseMantras.toFloat() / MANTRAS_PER_MALA },
            modifier = Modifier.size(RING_SIZE).clearAndSetSemantics {},
            color = practiceColor(mantra.colorArgb),
            strokeWidth = RING_STROKE,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
