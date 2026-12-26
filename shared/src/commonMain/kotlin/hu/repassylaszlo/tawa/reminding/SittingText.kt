package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The texts a sitting can begin and end with, each with the traditional one, in the language of the app. */
enum class SittingText(val default: Str) {
    /** Open as the sitting begins, while its time runs. */
    OPENING(Str.sitting_opening_default),

    /** Opens by itself in the last minute, and is on the screen of the ended sitting. */
    DEDICATION(Str.sitting_dedication_default),
}

/** What a sitting begins and ends with; `null` is nothing. */
data class SittingWords(val opening: String? = null, val dedication: String? = null)

/** What a sitting of [setup] begins and ends with, in the owner's [wordings] or the traditional ones. */
@Composable
fun sittingWords(setup: SittingSetup, wordings: Map<SittingText, String>): SittingWords {
    val shown = SittingText.entries.filter(setup::shows).associateWith { wordings[it] ?: stringResource(it.default) }
    return SittingWords(shown[SittingText.OPENING], shown[SittingText.DEDICATION])
}

/** The words of the [running] sitting, or else of the [ended] one. */
@Composable
fun SittingSettingsStore.words(running: Sitting?, ended: SittingOutcome?): SittingWords {
    val setups by setups.collectAsState(SittingSetups())
    val wordings by wordings.collectAsState(emptyMap())
    val own = if (running != null) running.setup else ended?.setup
    return sittingWords(own ?: setups.general, wordings)
}
