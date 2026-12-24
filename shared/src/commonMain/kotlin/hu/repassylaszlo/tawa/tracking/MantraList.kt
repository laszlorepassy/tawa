package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.contrastingInk
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor
import hu.repassylaszlo.tawa.practice.MenuItem
import java.text.NumberFormat

/** How much of the mantra's colour its card takes on. */
private const val CARD_TINT = 0.18f

/** Leaves the last card's buttons clear of the add button. */
private val FAB_ROOM = 88.dp

private val ADD_ONE_SIZE = 56.dp

@Composable
fun MantraList(
    mantras: List<MantraStats>,
    state: LazyListState,
    actions: MantraActions,
    onOpenCounter: (Long) -> Unit,
    onAsk: (MantraQuestion) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = FAB_ROOM),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(mantras, key = { it.practiceId }) { mantra ->
            MantraCard(mantra, actions, onOpenCounter = { onOpenCounter(mantra.practiceId) }, onAsk)
        }
    }
}

/** The whole card opens the counter; the button adds a mala, or opens the malas of a day when it is held. */
@Composable
private fun MantraCard(
    mantra: MantraStats,
    actions: MantraActions,
    onOpenCounter: () -> Unit,
    onAsk: (MantraQuestion) -> Unit,
) {
    val color = practiceColor(mantra.colorArgb)
    val numbers = rememberNumberFormat()
    Surface(
        onClick = onOpenCounter,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color.copy(alpha = CARD_TINT).compositeOver(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        // The name has the whole width of the card, so that large text does not break it inside a word.
        Column(Modifier.padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.md, bottom = Spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PracticeDot(mantra.colorArgb)
                Text(mantra.name, style = MaterialTheme.typography.titleMedium)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        pluralStringResource(Plural.mantras_malas, mantra.total, numbers.format(mantra.total)),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Detail(stringResource(Str.mantras_today, mantra.today))
                    MantraGoal(mantra)
                }
                AddOneButton(
                    color = color,
                    onAddOne = { actions.onAdd(mantra.practiceId, mantra.lastDay, 1) },
                    onChange = { onAsk(MantraQuestion.Change(mantra)) },
                )
                MantraMenu(mantra, actions, onAsk)
            }
        }
    }
}

/** How many there are of the mantras to be said, only as two numbers: neither what is left nor by when. */
@Composable
internal fun MantraGoal(mantra: MantraStats) {
    val goal = mantra.mantraGoal ?: return
    val numbers = rememberNumberFormat()
    Detail(stringResource(Str.mantras_of_goal, numbers.format(mantra.mantras), numbers.format(goal)))
}

@Composable
private fun AddOneButton(color: Color, onAddOne: () -> Unit, onChange: () -> Unit) {
    val label = stringResource(Str.mantras_add_one)
    Box(
        Modifier
            .size(ADD_ONE_SIZE)
            .clip(CircleShape)
            .background(color)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(Str.mantras_change),
                onLongClick = onChange,
                onClick = onAddOne,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "+1",
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.titleMedium,
            color = contrastingInk(color.toArgb()),
        )
    }
}

@Composable
private fun MantraMenu(mantra: MantraStats, actions: MantraActions, onAsk: (MantraQuestion) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val choose: (() -> Unit) -> () -> Unit = { action ->
        {
            expanded = false
            action()
        }
    }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(Str.practice_list_more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val ink = MaterialTheme.colorScheme.onSurface
            MenuItem(stringResource(Str.mantras_change), ink, choose { onAsk(MantraQuestion.Change(mantra)) })
            MenuItem(stringResource(Str.mantras_settings), ink, choose { actions.onEdit(mantra.practiceId) })
            MenuItem(
                stringResource(Str.practice_list_delete),
                MaterialTheme.colorScheme.error,
                choose { onAsk(MantraQuestion.Delete(mantra)) },
            )
        }
    }
}

/** The mantras with a button up and down each, which a screen reader can use too. */
@Composable
fun MantraOrderList(mantras: List<MantraStats>, onReorder: (List<Long>) -> Unit) {
    val ids = mantras.map { it.practiceId }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.sm)) {
        items(mantras, key = { it.practiceId }) { mantra ->
            val place = ids.indexOf(mantra.practiceId)
            val moveTo: (Int) -> Unit = { target ->
                onReorder(ids.toMutableList().apply { add(target, removeAt(place)) })
            }
            Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                PracticeDot(mantra.colorArgb)
                Text(
                    text = mantra.name,
                    modifier = Modifier.weight(1f).padding(start = Spacing.sm),
                    style = MaterialTheme.typography.bodyLarge,
                )
                IconButton(onClick = { moveTo(place - 1) }, enabled = place > 0) {
                    Icon(TawaIcons.ChevronUp, stringResource(Str.mantras_move_up, mantra.name))
                }
                IconButton(onClick = { moveTo(place + 1) }, enabled = place < ids.lastIndex) {
                    Icon(TawaIcons.ChevronDown, stringResource(Str.mantras_move_down, mantra.name))
                }
            }
        }
    }
}

@Composable
fun rememberNumberFormat(): NumberFormat {
    val locale = appLocale()
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}

@Composable
fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
