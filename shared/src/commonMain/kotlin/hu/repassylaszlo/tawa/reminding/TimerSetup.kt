package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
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

private val BUTTON_MAX_WIDTH = 400.dp

/**
 * What the next free sitting will be: its length and which of the timed [practices], `null` for an open one. That has
 * a practice of its own, [open], after the first of them.
 */
data class TimerChoice(
    val minutes: Int = DEFAULT_TIMER_MINUTES,
    val practiceId: Long? = null,
    val practices: List<Practice> = emptyList(),
    val open: Practice? = null,
) {
    val practice: Practice? get() = practices.find { it.id == practiceId }

    /** The length set in the editor of the practice; that of the open one is this until it is there. */
    val practiceMinutes: Int get() = (practice ?: open)?.timerMinutes ?: DEFAULT_TIMER_MINUTES

    val setupKey: String get() = practice?.setupKey ?: OPEN_SETUP_KEY

    @Composable
    internal fun openName(): String = open?.name ?: stringResource(Str.timer_open_practice)

    /** What the next sitting is called. */
    @Composable
    internal fun name(): String = practice?.name ?: openName()

    /** Whose setup is changed on the timer. */
    @Composable
    internal fun owner() = SetupOwner(setupKey, name())
}

/**
 * The Timer screen before a sitting: the practice, the length in the ring, and the button that begins
 * it. [quick] is under the ring, and [notices] come above them all.
 */
@Composable
@Suppress("LongParameterList")
internal fun TimerSetup(
    choice: TimerChoice,
    actions: TimerActions,
    modifier: Modifier = Modifier,
    quick: @Composable () -> Unit = {},
    notices: @Composable () -> Unit = {},
) {
    var choosingLength by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        notices()
        PracticePicker(choice, actions.onPractice)
        CountdownRing(
            1f,
            countdownText(choice.minutes),
            Modifier.sizeIn(maxWidth = RING_SIZE).aspectRatio(1f),
            onChoose = { choosingLength = true },
        )
        quick()
        PrimaryPillButton(
            stringResource(Str.timer_begin),
            modifier = Modifier.widthIn(max = BUTTON_MAX_WIDTH),
            onClick = actions.onStart,
        )
    }
    if (choosingLength) {
        TimerLengthSheet(choice.minutes, actions.onMinutes, onClose = { choosingLength = false })
    }
}

/** "Practice: Shiné", which opens the list of the timed practices, with the open one last. */
@Composable
private fun PracticePicker(choice: TimerChoice, onPractice: (Long?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { choosing = true }) {
        Text(
            stringResource(Str.timer_practice_of, choice.name()),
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
            options = choice.practices.map { it.id to it.name } + (null to choice.openName()),
            selected = choice.practiceId,
            onSelect = {
                choosing = false
                onPractice(it)
            },
            onDismiss = { choosing = false },
        )
    }
}
