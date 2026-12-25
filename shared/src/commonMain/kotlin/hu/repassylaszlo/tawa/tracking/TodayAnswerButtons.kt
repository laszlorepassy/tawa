package hu.repassylaszlo.tawa.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import hu.repassylaszlo.tawa.core.ui.component.RoundIconButton
import hu.repassylaszlo.tawa.core.ui.component.RoundTextButton
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/**
 * The buttons of a pending Today slot, all of one size: start the countdown (only where [onStart] is given), "No" (✕)
 * and "Yes" (✓). Where malas are counted ([malas]), "Yes" is one mala, and a pencil asks how many. Each content
 * description names the practice: a screen full of bare "Yes" buttons would otherwise be read out identically.
 */
@Composable
fun TodayAnswerButtons(
    practiceName: String,
    onStart: (() -> Unit)?,
    malas: MalaButtons? = null,
    onAnswer: (InAppEntryStatus) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (onStart != null) {
            RoundIconButton(TawaIcons.Play, stringResource(Str.today_start_a11y, practiceName), onClick = onStart)
        }
        RoundIconButton(TawaIcons.Close, stringResource(Str.today_answer_no_a11y, practiceName)) {
            onAnswer(InAppEntryStatus.MISSED)
        }
        if (malas == null) {
            RoundIconButton(TawaIcons.Check, stringResource(Str.today_answer_yes_a11y, practiceName)) {
                onAnswer(InAppEntryStatus.COMPLETED)
            }
        } else {
            val type = stringResource(Str.mantras_type_a11y, practiceName)
            RoundIconButton(TawaIcons.Pencil, type, onClick = malas.onType)
            RoundTextButton("+1", stringResource(Str.mantras_add_one_a11y, practiceName), malas.onAddOne)
        }
    }
}

/** The two ways to answer with malas: one, or as many as are typed. */
data class MalaButtons(val onAddOne: () -> Unit, val onType: () -> Unit)
