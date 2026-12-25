package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.DEFAULT_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.Practice

private val PICKER_ICON = 20.dp

/** What the next free sitting will be: its length and, if already chosen, which of the timed [practices]. */
data class TimerChoice(
    val minutes: Int = DEFAULT_TIMER_MINUTES,
    val practiceId: Long? = null,
    val practices: List<Practice> = emptyList(),
)

/**
 * The Timer screen before a sitting: the [saved] sets, the practice, the length in the ring, and the button that begins
 * it. [notices] come above them.
 */
@Composable
internal fun TimerSetup(
    choice: TimerChoice,
    actions: TimerActions,
    modifier: Modifier = Modifier,
    saved: SavedSets = SavedSets(),
    notices: @Composable () -> Unit = {},
) {
    var choosingLength by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        notices()
        SittingSetStrip(choice, saved)
        PracticePicker(choice, actions.onPractice)
        CountdownRing(
            1f,
            countdownText(choice.minutes),
            Modifier.sizeIn(maxWidth = RING_SIZE).aspectRatio(1f),
            onChoose = { choosingLength = true },
        )
        PrimaryPillButton(stringResource(Str.timer_begin), onClick = actions.onStart)
    }
    if (choosingLength) {
        TimerLengthSheet(choice.minutes, actions.onMinutes, onClose = { choosingLength = false })
    }
}

/** With one timed practice there is nothing to choose: every free sitting is that. */
@Composable
private fun PracticePicker(choice: TimerChoice, onPractice: (Long?) -> Unit) {
    val practices = choice.practices
    if (practices.size < 2) {
        SittingName(practices.firstOrNull()?.name)
        return
    }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val chosen = practices.find { it.id == choice.practiceId }
    TextButton(onClick = { choosing = true }) {
        Text(
            chosen?.name ?: stringResource(Str.timer_practice),
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            TawaIcons.ChevronDown,
            contentDescription = null,
            modifier = Modifier.padding(start = Spacing.xs).size(PICKER_ICON),
        )
    }
    if (choosing) {
        SingleChoiceDialog(
            title = stringResource(Str.timer_practice),
            options = listOf(null to stringResource(Str.timer_practice_later)) + practices.map { it.id to it.name },
            selected = chosen?.id,
            onSelect = {
                choosing = false
                onPractice(it)
            },
            onDismiss = { choosing = false },
        )
    }
}
