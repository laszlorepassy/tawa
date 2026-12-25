package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.scrollbar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.rememberTimeOfDayFormat
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.tracking.rememberNumberFormat

private val CHEVRON_SIZE = 20.dp

/**
 * The button over the form of a new practice that opens the [PracticePreset]s. [onChoose] gets the chosen one and its
 * name in the language of the app.
 */
@Composable
fun PracticeTemplates(onChoose: (PresetPractice, String) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { isOpen = true }, modifier = modifier.fillMaxWidth()) {
        Text(stringResource(Str.presets_title))
        Spacer(Modifier.width(Spacing.sm))
        Icon(TawaIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(CHEVRON_SIZE))
    }
    if (isOpen) {
        PracticeTemplatesDialog(
            onChoose = { practice, name ->
                isOpen = false
                onChoose(practice, name)
            },
            onDismiss = { isOpen = false },
        )
    }
}

/** A tap on a template chooses it. */
@Composable
fun PracticeTemplatesDialog(onChoose: (PresetPractice, String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Str.presets_title)) },
        text = {
            val scroll = rememberScrollState()
            Column(Modifier.scrollbar(scroll).verticalScroll(scroll).padding(end = Spacing.lg)) {
                PracticePreset.entries.forEach { TemplateRow(it.practice, onChoose) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}

@Composable
private fun TemplateRow(practice: PresetPractice, onChoose: (PresetPractice, String) -> Unit) {
    val name = stringResource(practice.nameRes)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.SettingsRow)
            .clickable(role = Role.Button) { onChoose(practice, name) }
            .padding(vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        listOfNotNull(practice.descriptionRes?.let { stringResource(it) }, templateDetail(practice)).forEach {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the form is filled with, read from the same data that fills it. */
@Composable
private fun templateDetail(practice: PresetPractice): String {
    val timeFormat = rememberTimeOfDayFormat()
    return when {
        practice.type == PracticeType.TIMED && practice.reminders.size == 1 -> stringResource(
            Str.presets_detail_timed_once,
            practice.timerMinutes,
            timeFormat.format(practice.reminders.first()),
        )
        practice.type == PracticeType.TIMED && practice.reminders.size == 2 -> stringResource(
            Str.presets_detail_timed_twice,
            practice.timerMinutes,
            timeFormat.format(practice.reminders.first()),
            timeFormat.format(practice.reminders.last()),
        )
        practice.type == PracticeType.TIMED -> stringResource(
            Str.presets_detail_timed,
            practice.timerMinutes,
            practice.reminders.size,
            timeFormat.format(practice.reminders.first()),
            timeFormat.format(practice.reminders.last()),
        )
        practice.mantraGoal != null -> stringResource(
            Str.presets_detail_ngondro,
            rememberNumberFormat().format(practice.mantraGoal),
            timeFormat.format(practice.reminders.first()),
        )
        practice.type == PracticeType.UNTIMED -> stringResource(Str.presets_detail_untimed)
        else -> stringResource(Str.presets_detail_count, timeFormat.format(practice.reminders.first()))
    }
}
