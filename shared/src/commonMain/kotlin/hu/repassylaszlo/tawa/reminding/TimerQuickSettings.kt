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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.HintedIconButton
import hu.repassylaszlo.tawa.core.ui.component.SectionHeader
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

private enum class Quick { SIGNAL, INTERVAL, TEXTS }

/** What is often changed before a sitting, one icon each; the rows are those of [SittingSettingsContent]. */
@Composable
internal fun TimerQuickSettings(signal: SignalSettings, viewModel: SittingSettingsViewModel = tawaViewModel()) {
    var open by rememberSaveable { mutableStateOf<Quick?>(null) }
    val interval by viewModel.intervalGong.collectAsState()
    val texts by viewModel.texts.collectAsState()
    val shown = SittingText.entries.filter { texts[it]?.isShown == true }
    val textNames = shown.map { stringResource(it.title) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        QuickButton(Quick.SIGNAL, Str.timer_quick_signal, signal.chosen()) { open = it }
        QuickButton(
            Quick.INTERVAL,
            Str.settings_sitting_interval,
            intervalLabel(interval).takeIf { interval != IntervalGong.OFF },
        ) { open = it }
        QuickButton(Quick.TEXTS, Str.timer_quick_texts, textNames.joinToString(", ").ifEmpty { null }) { open = it }
    }
    when (open) {
        Quick.SIGNAL -> QuickSheet(Str.timer_quick_signal, onClose = { open = null }) { signal.rows() }
        Quick.INTERVAL -> IntervalGongDialog(viewModel, onClose = { open = null })
        Quick.TEXTS -> QuickSheet(Str.timer_quick_texts, onClose = { open = null }) { SittingTextRows(viewModel) }
        null -> Unit
    }
}

/** [chosen] is `null` for what is off, which is struck through. */
@Composable
private fun QuickButton(quick: Quick, name: Str, chosen: String?, onOpen: (Quick) -> Unit) {
    val icon = when (quick) {
        Quick.SIGNAL -> TawaIcons.Bell
        Quick.INTERVAL -> TawaIcons.Gong
        Quick.TEXTS -> TawaIcons.Book
    }
    val label = "${stringResource(name)}: ${chosen ?: stringResource(Str.settings_off)}"
    HintedIconButton(icon, label, isOff = chosen == null) { onOpen(quick) }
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
