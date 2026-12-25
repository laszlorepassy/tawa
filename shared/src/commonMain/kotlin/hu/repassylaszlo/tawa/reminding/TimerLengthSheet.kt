@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.domain.model.MIN_TIMER_MINUTES
import kotlinx.coroutines.launch

/** Test tags of the list that is spun and of the field that is typed in. */
const val TIMER_LENGTH_WHEEL_TEST_TAG = "timer_length_wheel"
const val TIMER_LENGTH_FIELD_TEST_TAG = "timer_length_field"

@Suppress("MagicNumber")
private val QUICK_MINUTES = listOf(5, 10, 15, 20, 25, 30, 45, 60, 120, 180)
private const val ROWS_BESIDE = 1
private const val MAX_DIGITS = 3
private const val MINUTES_IN_HOUR = 60
private val ROW_HEIGHT = Dimens.MinTouchTarget
private val WHEEL_WIDTH = 160.dp
private val FIELD_WIDTH = 120.dp

/**
 * Chooses the length of a sitting, from the bottom of the screen. A tap on one of the usual lengths closes it; the
 * others can be spun to, or typed. What is chosen counts at once, so no way of closing it loses that.
 */
@Composable
internal fun TimerLengthSheet(initial: Int, onMinutes: (Int) -> Unit, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state) {
        TimerLengthPicker(initial, onMinutes, onDone = {
            scope.launch { state.hide() }.invokeOnCompletion { onClose() }
        })
    }
}

/** What is in the [TimerLengthSheet]. */
@Composable
internal fun TimerLengthPicker(initial: Int, onMinutes: (Int) -> Unit, onDone: () -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(initial) }
    var typed by rememberSaveable { mutableStateOf(initial.toString()) }
    val choose: (Int) -> Unit = {
        minutes = it
        onMinutes(it)
    }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Str.timer_length), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)) {
            QUICK_MINUTES.forEach { quick ->
                FilterChip(
                    selected = quick == minutes,
                    onClick = {
                        choose(quick)
                        onDone()
                    },
                    label = {
                        val hours = quick / MINUTES_IN_HOUR
                        val isHours = hours > 0 && quick % MINUTES_IN_HOUR == 0
                        Text(if (isHours) stringResource(Str.hours_value, hours) else quick.toString())
                    },
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MinuteWheel(minutes) {
                choose(it)
                typed = it.toString()
            }
            OutlinedTextField(
                value = typed,
                onValueChange = { text ->
                    typed = text.filter(Char::isDigit).take(MAX_DIGITS)
                    typed.toIntOrNull()?.takeIf { it in MIN_TIMER_MINUTES..MAX_TIMER_MINUTES }?.let(choose)
                },
                label = { Text(stringResource(Str.timer_length_field)) },
                isError = typed.toIntOrNull() !in MIN_TIMER_MINUTES..MAX_TIMER_MINUTES,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.width(FIELD_WIDTH).testTag(TIMER_LENGTH_FIELD_TEST_TAG),
            )
        }
        PrimaryPillButton(
            stringResource(Str.timer_length_done),
            onClick = onDone,
            modifier = Modifier.padding(bottom = Spacing.lg),
        )
    }
}

/** The lengths under each other, with the chosen one in the middle; [onTurn] gets each that comes there. */
@Composable
private fun MinuteWheel(minutes: Int, onTurn: (Int) -> Unit) {
    val list = rememberLazyListState(minutes - MIN_TIMER_MINUTES)
    val scope = rememberCoroutineScope()
    val halfRow = with(LocalDensity.current) { ROW_HEIGHT.roundToPx() / 2 }
    val centred by remember {
        derivedStateOf {
            val next = if (list.firstVisibleItemScrollOffset > halfRow) 1 else 0
            list.firstVisibleItemIndex + next + MIN_TIMER_MINUTES
        }
    }
    LaunchedEffect(minutes) {
        // Typed. While it turns, it is the wheel that leads.
        if (!list.isScrollInProgress && centred != minutes) list.scrollToItem(minutes - MIN_TIMER_MINUTES)
    }
    LaunchedEffect(centred) { if (centred != minutes) onTurn(centred) }
    LaunchedEffect(list.isScrollInProgress) {
        // The wheel of a mouse stops anywhere.
        if (!list.isScrollInProgress) list.animateScrollToItem(centred - MIN_TIMER_MINUTES)
    }
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(WHEEL_WIDTH)
                .height(ROW_HEIGHT)
                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium),
        )
        LazyColumn(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(vertical = ROW_HEIGHT * ROWS_BESIDE),
            modifier = Modifier
                .width(WHEEL_WIDTH)
                .height(ROW_HEIGHT * (2 * ROWS_BESIDE + 1))
                .testTag(TIMER_LENGTH_WHEEL_TEST_TAG),
        ) {
            items(MAX_TIMER_MINUTES - MIN_TIMER_MINUTES + 1) { index ->
                WheelRow(index + MIN_TIMER_MINUTES, isChosen = index + MIN_TIMER_MINUTES == centred) {
                    scope.launch { list.animateScrollToItem(index) }
                }
            }
        }
    }
}

@Composable
private fun WheelRow(minutes: Int, isChosen: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(ROW_HEIGHT).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(Str.minutes_value, minutes),
            style = MaterialTheme.typography.titleLarge,
            color = with(MaterialTheme.colorScheme) { if (isChosen) onSecondaryContainer else onSurfaceVariant },
        )
    }
}
