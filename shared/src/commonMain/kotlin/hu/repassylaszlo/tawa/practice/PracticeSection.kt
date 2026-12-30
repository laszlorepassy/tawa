package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.MAX_MANTRA_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MAX_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_WEEKLY_GOAL
import hu.repassylaszlo.tawa.domain.model.PracticeType

private const val DEFAULT_WEEKLY_GOAL = 3

/**
 * What a "Yes" means for this practice (a timed sitting, a number of malas, or only that it was done), how much of it
 * makes a day or a week complete, and the malas from before the app and the goal of all the mantras for the second
 * kind. The length of the sittings is set on the page of the practice.
 */
@Composable
fun PracticeSection(state: PracticeEditorUiState, onPracticeChange: (PracticeAction) -> Unit) {
    Column(modifier = Modifier.padding(top = Spacing.xl)) {
        FieldLabel(stringResource(Str.practice_editor_practice_label))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            PracticeType.entries.forEach { type ->
                PracticeTypeChip(type, selected = type == state.practiceType) {
                    onPracticeChange(PracticeAction.Type(type))
                }
            }
        }
        Text(
            stringResource(typeHintOf(state.practiceType)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GoalFields(state, onPracticeChange)
        if (state.practiceType == PracticeType.COUNT) {
            EarlierMalasField(state.earlierMalas) { onPracticeChange(PracticeAction.EarlierMalas(it)) }
            MantraGoalField(state.mantraGoal) { onPracticeChange(PracticeAction.MantraGoal(it)) }
        }
    }
}

/** A goal for each day, or on how many days of a week. */
@Composable
private fun GoalFields(state: PracticeEditorUiState, onPracticeChange: (PracticeAction) -> Unit) {
    val days = state.weeklyGoal
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        FilterChip(
            selected = days == null,
            onClick = { onPracticeChange(PracticeAction.WeeklyGoal(null)) },
            label = { Text(stringResource(Str.practice_editor_per_day)) },
        )
        FilterChip(
            selected = days != null,
            onClick = { onPracticeChange(PracticeAction.WeeklyGoal(days ?: DEFAULT_WEEKLY_GOAL)) },
            label = { Text(stringResource(Str.practice_editor_per_week)) },
        )
    }
    if (days == null) {
        NumberStepper(
            label = stringResource(goalLabelOf(state.practiceType)),
            value = state.dailyGoal,
            onValueChange = { onPracticeChange(PracticeAction.DailyGoal(it)) },
            range = MIN_DAILY_GOAL..MAX_DAILY_GOAL,
        )
    } else {
        NumberStepper(
            label = stringResource(Str.practice_editor_goal_days),
            value = days,
            onValueChange = { onPracticeChange(PracticeAction.WeeklyGoal(it)) },
            range = MIN_WEEKLY_GOAL..MAX_WEEKLY_GOAL,
        )
    }
}

private fun typeHintOf(type: PracticeType) = when (type) {
    PracticeType.TIMED -> Str.practice_type_timed_hint
    PracticeType.COUNT -> Str.practice_type_count_hint
    PracticeType.UNTIMED -> Str.practice_type_untimed_hint
}

@Composable
private fun EarlierMalasField(malas: Int, onChange: (Int) -> Unit) = AmountField(
    label = stringResource(Str.practice_editor_earlier_malas),
    hint = stringResource(Str.practice_editor_earlier_malas_hint),
    amount = malas,
    highest = MAX_EARLIER_MALAS,
    onChange = onChange,
)

@Composable
private fun MantraGoalField(mantras: Int?, onChange: (Int) -> Unit) = AmountField(
    label = stringResource(Str.practice_editor_total_goal),
    hint = stringResource(Str.practice_editor_mantra_goal_hint),
    amount = mantras ?: 0,
    highest = MAX_MANTRA_GOAL,
    onChange = onChange,
)

/** Zero is an empty field, so that typing does not add digits to the zero. */
@Composable
private fun AmountField(label: String, hint: String, amount: Int, highest: Int, onChange: (Int) -> Unit) {
    FieldLabel(label, modifier = Modifier.padding(top = Spacing.md))
    OutlinedTextField(
        value = if (amount == 0) "" else amount.toString(),
        onValueChange = { typed ->
            onChange(typed.filter(Char::isDigit).take(highest.toString().length).toIntOrNull() ?: 0)
        },
        placeholder = { Text("0") },
        supportingText = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().fieldLabel(label),
    )
}

@Composable
private fun PracticeTypeChip(type: PracticeType, selected: Boolean, onClick: () -> Unit) {
    val label = when (type) {
        PracticeType.TIMED -> Str.practice_type_timed
        PracticeType.COUNT -> Str.practice_type_count
        PracticeType.UNTIMED -> Str.practice_type_untimed
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
    )
}

private fun goalLabelOf(type: PracticeType): Str = when (type) {
    PracticeType.TIMED -> Str.practice_editor_goal_sittings
    PracticeType.COUNT -> Str.practice_editor_goal_malas
    PracticeType.UNTIMED -> Str.practice_editor_goal_times
}
