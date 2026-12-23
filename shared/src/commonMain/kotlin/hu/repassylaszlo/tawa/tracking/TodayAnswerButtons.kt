package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The glyph inside a slot button. */
private val SLOT_ICON_SIZE = 20.dp

/**
 * The buttons of a pending Today slot, all of one size and look: start the countdown (only where [onStart] is
 * given), "No" (✕) and "Yes" (✓). They have no visible text, so each content description names the practice — a
 * screen full of bare "Yes" buttons would otherwise announce identically.
 */
@Composable
fun TodayAnswerButtons(practiceName: String, onStart: (() -> Unit)?, onAnswer: (InAppEntryStatus) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onStart != null) {
            SlotButton(TawaIcons.Play, stringResource(Str.today_start_a11y, practiceName), onStart)
        }
        SlotButton(TawaIcons.Close, stringResource(Str.today_answer_no_a11y, practiceName)) {
            onAnswer(InAppEntryStatus.MISSED)
        }
        SlotButton(TawaIcons.Check, stringResource(Str.today_answer_yes_a11y, practiceName)) {
            onAnswer(InAppEntryStatus.COMPLETED)
        }
    }
}

/** Material's outlined icon button: 40dp painted, 48dp to touch. */
@Composable
private fun SlotButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    OutlinedIconButton(onClick = onClick) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(SLOT_ICON_SIZE))
    }
}
