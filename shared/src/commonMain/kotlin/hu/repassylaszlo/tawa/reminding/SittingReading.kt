package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The dedication can be opened when this much is left. A sitting that is no longer has it only at its end. */
private const val LAST_MILLIS = 60_000L
private val TOGGLE_ICON = 20.dp

/** The texts of the running sitting: its [words], the [open] one, and [onOpen], where `null` closes it. */
data class SittingReading(
    val words: SittingWords = SittingWords(),
    val open: SittingText? = null,
    val onOpen: (SittingText?) -> Unit = {},
) {
    /** What can be read with [leftMillis] to go of [minutes], in the order of the sitting. */
    fun textsAt(leftMillis: Long, minutes: Int): List<Pair<SittingText, String>> = listOfNotNull(
        words.opening?.let { SittingText.OPENING to it },
        words.dedication?.takeIf { minutes > 1 && leftMillis <= LAST_MILLIS }?.let { SittingText.DEDICATION to it },
    )
}

/** A link for each of [texts], and below them the [open] one, which scrolls if there is no room for it. */
@Composable
internal fun ColumnScope.SittingTexts(
    texts: List<Pair<SittingText, String>>,
    open: SittingText?,
    onOpen: (SittingText?) -> Unit,
) {
    if (texts.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.Center) {
        texts.forEach { (text, _) ->
            key(text) { TextToggle(text, text == open, onToggle = { onOpen(text.takeUnless { it == open }) }) }
        }
    }
    val wording = texts.find { it.first == open }?.second ?: return
    key(open) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SittingWordsText(wording, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun TextToggle(text: SittingText, isOpen: Boolean, onToggle: () -> Unit) {
    TextButton(
        onClick = onToggle,
        modifier = Modifier.semantics {
            val toggle = {
                onToggle()
                true
            }
            if (isOpen) collapse(action = toggle) else expand(action = toggle)
        },
    ) {
        Text(stringResource(if (text == SittingText.OPENING) Str.sitting_opening else Str.sitting_dedication))
        Icon(
            if (isOpen) TawaIcons.ChevronUp else TawaIcons.ChevronDown,
            contentDescription = null,
            modifier = Modifier.padding(start = Spacing.xs).size(TOGGLE_ICON),
        )
    }
}
