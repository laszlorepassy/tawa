package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.ChoiceRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The rows that choose the sound of the start and that of the end, for where a sitting is signalled with a sound. */
@Composable
fun SittingSoundRows(viewModel: SittingSettingsViewModel = tawaViewModel()) {
    val sounds by viewModel.sounds.collectAsState()
    var choosing by rememberSaveable { mutableStateOf<SittingMoment?>(null) }
    Column {
        SittingMoment.entries.forEach { moment ->
            SettingsNavigationRow(
                title = stringResource(moment.soundTitle),
                subtitle = stringResource(sounds.getValue(moment).label),
                onClick = { choosing = moment },
                icon = TawaIcons.Sound,
            )
            SettingsRowDivider()
        }
    }
    choosing?.let { moment ->
        SoundDialog(
            title = stringResource(moment.soundTitle),
            initial = sounds.getValue(moment),
            onPlay = viewModel::preview,
            onConfirm = {
                viewModel.setSound(moment, it)
                choosing = null
            },
            onDismiss = { choosing = null },
        )
        DisposableEffect(moment) { onDispose(viewModel::stopPreview) }
    }
}

/** Choosing plays the sound; only OK keeps it, so that all of them can be listened to first. */
@Composable
private fun SoundDialog(
    title: String,
    initial: GongSound,
    onPlay: (GongSound) -> Unit,
    onConfirm: (GongSound) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(stringResource(Str.settings_sitting_sound_hint), style = MaterialTheme.typography.bodyMedium)
                Column(modifier = Modifier.selectableGroup()) {
                    GongSound.entries.forEach { sound ->
                        ChoiceRow(
                            label = stringResource(sound.label),
                            selected = sound == chosen,
                            onClick = {
                                chosen = sound
                                onPlay(sound)
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(chosen) }) { Text(stringResource(Str.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) } },
    )
}
