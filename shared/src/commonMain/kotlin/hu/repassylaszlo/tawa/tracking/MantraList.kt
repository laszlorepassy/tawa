package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.MoreButton
import hu.repassylaszlo.tawa.core.ui.component.MoreItem
import hu.repassylaszlo.tawa.core.ui.component.PracticeDot
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.contrastingInk
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor
import java.text.NumberFormat

/** How much of the mantra's colour its card takes on. */
private const val CARD_TINT = 0.18f

private val BUTTON_HEIGHT = 48.dp

/** Room for the longer label, so that both are the same size, and two of them fit on a narrow phone. */
private val BUTTON_WIDTH = 144.dp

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
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(mantras, key = { it.practiceId }) { mantra ->
            MantraCard(mantra, actions, onOpenCounter = { onOpenCounter(mantra.practiceId) }, onAsk)
        }
    }
}

/**
 * What was said of a mantra, with its two buttons beside it, or below where there is no room: one opens the counter,
 * the other adds a mala, or opens the malas of a day when it is held.
 */
@Composable
private fun MantraCard(
    mantra: MantraStats,
    actions: MantraActions,
    onOpenCounter: () -> Unit,
    onAsk: (MantraQuestion) -> Unit,
) {
    val color = practiceColor(mantra.colorArgb)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color.copy(alpha = CARD_TINT).compositeOver(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box {
            Column(Modifier.padding(start = Spacing.lg, end = Spacing.md, top = Spacing.md, bottom = Spacing.md)) {
                MantraName(mantra, Modifier.padding(end = Dimens.CompactIconButton))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MantraCount(mantra, Modifier.padding(end = Spacing.md))
                    // The space keeps them clear of the three dots when they are beside the numbers.
                    FlowRow(
                        modifier = Modifier.padding(top = Spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        CardButton(stringResource(Str.mantras_counter), color, onOpenCounter)
                        CardButton(
                            stringResource(Str.mantras_add_one),
                            color,
                            onClick = { actions.onAdd(mantra.practiceId, mantra.lastDay, 1) },
                            onHold = { onAsk(MantraQuestion.Change(mantra)) },
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd)) { MantraMenu(mantra, actions, onAsk) }
        }
    }
}

/** All the malas with today's beside them, and the goal. */
@Composable
private fun MantraCount(mantra: MantraStats, modifier: Modifier = Modifier) = Column(modifier) {
    val numbers = rememberNumberFormat()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            pluralStringResource(Plural.mantras_malas, mantra.total, numbers.format(mantra.total)),
            modifier = Modifier.alignByBaseline(),
            style = MaterialTheme.typography.headlineMedium,
        )
        Detail(stringResource(Str.mantras_today, mantra.today), Modifier.alignByBaseline())
    }
    MantraGoal(mantra)
}

@Composable
private fun MantraName(mantra: MantraStats, modifier: Modifier = Modifier) = Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    PracticeDot(mantra.colorArgb)
    Text(mantra.name, style = MaterialTheme.typography.titleMedium)
}

/** How many there are of the mantras to be said, only as two numbers: neither what is left nor by when. */
@Composable
internal fun MantraGoal(mantra: MantraStats) {
    val goal = mantra.mantraGoal ?: return
    val numbers = rememberNumberFormat()
    Detail(stringResource(Str.mantras_of_goal, numbers.format(mantra.mantras), numbers.format(goal)))
}

/** The buttons of the card, alike; [onHold] is what a long press does, if anything. */
@Composable
private fun CardButton(label: String, color: Color, onClick: () -> Unit, onHold: (() -> Unit)? = null) {
    Box(
        Modifier
            .sizeIn(minWidth = BUTTON_WIDTH, minHeight = BUTTON_HEIGHT)
            .clip(CircleShape)
            .background(color)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = onHold?.let { stringResource(Str.mantras_change) },
                onLongClick = onHold,
                onClick = onClick,
            )
            .padding(horizontal = Spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = contrastingInk(color.toArgb()))
    }
}

@Composable
private fun MantraMenu(mantra: MantraStats, actions: MantraActions, onAsk: (MantraQuestion) -> Unit) = MoreButton(
    listOf(
        MoreItem(stringResource(Str.mantras_change)) { onAsk(MantraQuestion.Change(mantra)) },
        MoreItem(stringResource(Str.mantras_settings)) { actions.onEdit(mantra.practiceId) },
        MoreItem(stringResource(Str.practice_list_delete), isDestructive = true) {
            onAsk(MantraQuestion.Delete(mantra))
        },
    ),
    modifier = Modifier.size(Dimens.CompactIconButton),
)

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
fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
