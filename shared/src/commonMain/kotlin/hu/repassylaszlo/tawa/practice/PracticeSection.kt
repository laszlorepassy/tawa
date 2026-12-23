package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.MAX_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.PracticeType

/**
 * What a "Yes" means for this practice (a timed sitting, or a number of malas), the timer's length for the
 * first kind, and how much of it makes a day complete.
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
        if (state.practiceType == PracticeType.TIMED) {
            TimerLengthField(
                minutes = state.timerMinutes,
                onMinutesChange = { onPracticeChange(PracticeAction.TimerMinutes(it)) },
            )
        }
        NumberStepper(
            label = stringResource(goalLabelOf(state.practiceType)),
            value = state.dailyGoal,
            onValueChange = { onPracticeChange(PracticeAction.DailyGoal(it)) },
            modifier = Modifier.padding(top = Spacing.md),
            range = MIN_DAILY_GOAL..MAX_DAILY_GOAL,
        )
    }
}

@Composable
private fun PracticeTypeChip(type: PracticeType, selected: Boolean, onClick: () -> Unit) {
    val label = when (type) {
        PracticeType.TIMED -> Str.practice_type_timed
        PracticeType.COUNT -> Str.practice_type_count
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
}
