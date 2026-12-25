package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
import hu.repassylaszlo.tawa.core.ui.component.PageCard
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.ProgressLine
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** Today's malas, a button for one more, and a pencil to type how many there are. */
@Composable
fun MantraTodayCard(mantra: MantraStats, goal: Int?, onAddMala: () -> Unit, onSetToday: (Int) -> Unit) {
    var isTyping by rememberSaveable { mutableStateOf(false) }
    PageCard {
        Text(
            stringResource(Str.practice_on_this_day, malasOfGoalText(mantra.today, goal)),
            style = MaterialTheme.typography.headlineSmall,
        )
        goal?.let { ProgressLine(mantra.today.toFloat() / it) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            PrimaryPillButton(stringResource(Str.mantras_add_one), onClick = onAddMala, modifier = Modifier.weight(1f))
            OutlinedIconButton(onClick = { isTyping = true }, modifier = Modifier.size(Dimens.PrimaryButtonHeight)) {
                Icon(TawaIcons.Pencil, stringResource(Str.mantras_type_a11y, mantra.name))
            }
        }
    }
    if (isTyping) {
        MalasOfDayDialog(
            day = stringResource(Str.mala_count_on_day),
            current = mantra.today,
            onConfirm = {
                onSetToday(it)
                isTyping = false
            },
            onDismiss = { isTyping = false },
        )
    }
}

/** The way to the counter, in the colour of the counter. */
@Composable
fun MantraCounterCard(mantra: MantraStats, onOpen: () -> Unit) = Surface(
    onClick = onOpen,
    modifier = Modifier.widthIn(max = CARDS_MAX_WIDTH).fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = counterColor(),
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
) {
    Row(
        Modifier.padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(TawaIcons.Beads, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Str.mantras_counter), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Str.mantras_counter_info, mantra.looseMantras, MANTRAS_PER_MALA),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Icon(TawaIcons.ChevronEnd, contentDescription = null)
    }
}
