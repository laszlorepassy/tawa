@file:OptIn(ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.HintedIconButton
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** What is often changed before a sitting, one icon each; the rows are those of [SittingSettingsContent]. */
@Composable
internal fun TimerQuickSettings(owner: SetupOwner, signal: SignalSettings) {
    var open by rememberSaveable { mutableStateOf<QuickSetting?>(null) }
    val editor = setupEditor(owner.key)
    val texts = SittingText.entries.filter(editor.setup::shows).map { stringResource(it.title) }
    val chosen = mapOf(
        QuickSetting.SIGNAL to heard(editor.setup, signal),
        QuickSetting.TEXTS to texts.joinToString(", ").ifEmpty { null },
    )
    TimerQuickButtons(chosen) { open = it }
    open?.let { setting ->
        QuickSheet(setting.label, onClose = { open = null }) {
            when (setting) {
                QuickSetting.SIGNAL -> SignalRows(editor, signal)
                QuickSetting.TEXTS -> SittingTextRows(editor)
            }
        }
    }
}

/** What is heard of a sitting; `null` when it is silent from its start to its end. */
@Composable
private fun heard(setup: SittingSetup, signal: SignalSettings): String? {
    val interval = setup.intervalGong.takeIf { it != IntervalGong.OFF }
        ?.let { "${stringResource(Str.settings_sitting_interval)}: ${intervalLabel(it)}" }
    return listOfNotNull(signal.chosen(setup), interval).joinToString(", ").ifEmpty { null }
}

/** An icon for each setting with what is [chosen] in it; one with nothing chosen is off, and struck through. */
@Composable
fun TimerQuickButtons(chosen: Map<QuickSetting, String?>, onOpen: (QuickSetting) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        QuickSetting.entries.forEach { setting ->
            val value = chosen[setting]
            val label = "${stringResource(setting.label)}: ${value ?: stringResource(Str.settings_off)}"
            HintedIconButton(setting.icon, label, isOff = value == null) { onOpen(setting) }
        }
    }
}

@Composable
private fun QuickSheet(title: Str, onClose: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
            SectionHeader(stringResource(title))
            content()
        }
    }
}
