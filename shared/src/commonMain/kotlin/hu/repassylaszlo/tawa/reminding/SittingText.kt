package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** The texts a sitting can begin and end with, each with the traditional one, in the language of the app. */
enum class SittingText(val default: Str) {
    /** Open as the sitting begins, while its time runs. */
    OPENING(Str.sitting_opening_default),

    /** To be opened in the last minute, and on the screen of the ended sitting. */
    DEDICATION(Str.sitting_dedication_default),
}

/** Whether a [SittingText] is shown; [own] is the owner's wording, `null` for the traditional one. */
@Serializable
data class SittingTextChoice(val isShown: Boolean = false, val own: String? = null)

/** What a sitting begins and ends with; `null` is nothing. */
data class SittingWords(val opening: String? = null, val dedication: String? = null)

@Composable
fun Flow<Map<SittingText, SittingTextChoice>>.words(): SittingWords {
    val choices by collectAsState(emptyMap())
    return SittingWords(wording(choices, SittingText.OPENING), wording(choices, SittingText.DEDICATION))
}

@Composable
private fun wording(choices: Map<SittingText, SittingTextChoice>, text: SittingText): String? =
    choices[text]?.takeIf { it.isShown }?.let { it.own ?: stringResource(text.default) }
