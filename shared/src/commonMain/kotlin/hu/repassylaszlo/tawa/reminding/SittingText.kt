package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlinx.coroutines.flow.Flow

/** The texts a sitting can begin and end with, each with the traditional one, in the language of the app. */
enum class SittingText(val default: Str) {
    /** Read on a page of its own before the sitting. */
    OPENING(Str.sitting_opening_default),
    DEDICATION(Str.sitting_dedication_default),
}

/** Whether a [SittingText] is shown; [own] is the owner's wording, `null` for the traditional one. */
data class SittingTextChoice(val isShown: Boolean = false, val own: String? = null)

/** One of the texts as it is shown; under the traditional one stands where it is from. */
data class SittingWording(val text: String, val isOwn: Boolean = false)

/** What a sitting begins and ends with; `null` is nothing. */
data class SittingWords(val opening: SittingWording? = null, val dedication: SittingWording? = null)

@Composable
fun Flow<Map<SittingText, SittingTextChoice>>.words(): SittingWords {
    val choices by collectAsState(emptyMap())
    return SittingWords(wording(choices, SittingText.OPENING), wording(choices, SittingText.DEDICATION))
}

@Composable
private fun wording(choices: Map<SittingText, SittingTextChoice>, text: SittingText): SittingWording? =
    choices[text]?.takeIf { it.isShown }?.let {
        SittingWording(it.own ?: stringResource(text.default), isOwn = it.own != null)
    }
