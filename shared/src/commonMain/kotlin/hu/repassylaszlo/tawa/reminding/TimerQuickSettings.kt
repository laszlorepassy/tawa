package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.HintedIconButton
import hu.repassylaszlo.tawa.core.ui.component.SettingsSheet
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** All that can be set for the sittings of the practice whose [setupKey] is [key], one icon each. */
@Composable
internal fun TimerQuickSettings(key: String, signal: SignalSettings) {
    var open by rememberSaveable { mutableStateOf<QuickSetting?>(null) }
    val editor = setupEditor(key)
    val texts = SittingText.entries.filter(editor.setup::shows).map { stringResource(it.title) }
    val on = stringResource(Str.settings_on)
    val chosen = buildMap {
        put(QuickSetting.SIGNAL, heard(editor.setup, signal))
        put(QuickSetting.TEXTS, texts.joinToString(", ").ifEmpty { null })
        signal.doNotDisturb?.let { put(QuickSetting.DO_NOT_DISTURB, on.takeIf { _ -> it.isOn() }) }
    }
    TimerQuickButtons(chosen) { open = it }
    open?.let { setting ->
        SettingsSheet(stringResource(setting.label), onClose = { open = null }) {
            when (setting) {
                QuickSetting.SIGNAL -> SignalRows(editor, signal)
                QuickSetting.TEXTS -> SittingTextRows(editor)
                QuickSetting.DO_NOT_DISTURB -> {
                    SettingsNote(stringResource(Str.sitting_settings_common))
                    signal.doNotDisturb?.row?.invoke()
                }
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

/**
 * An icon for each setting there is, with what is [chosen] in it. One with nothing chosen is off, and struck through.
 */
@Composable
fun TimerQuickButtons(chosen: Map<QuickSetting, String?>, onOpen: (QuickSetting) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        chosen.forEach { (setting, value) ->
            val label = "${stringResource(setting.label)}: ${value ?: stringResource(Str.settings_off)}"
            HintedIconButton(setting.icon, label, isOff = value == null) { onOpen(setting) }
        }
    }
}
