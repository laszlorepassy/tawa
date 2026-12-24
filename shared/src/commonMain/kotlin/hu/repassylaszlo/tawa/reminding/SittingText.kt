package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlinx.coroutines.flow.Flow

/** How long the opening text stays in a sitting without a preparation. */
private const val OPENING_MILLIS = 30_000L
private const val MILLIS_IN_MINUTE = 60_000L

/** The texts a sitting can begin and end with, each with the traditional one, in the language of the app. */
enum class SittingText(val default: Str) {
    /** Refuge and intention. */
    OPENING(Str.sitting_opening_default),
    DEDICATION(Str.sitting_dedication_default),
}

/** Whether a [SittingText] is shown; [own] is the owner's wording, `null` for the traditional one. */
data class SittingTextChoice(val isShown: Boolean = false, val own: String? = null)

/** What a sitting begins and ends with; `null` is nothing. */
data class SittingWords(val opening: String? = null, val dedication: String? = null)

/** [text] is shown on the screen of a running sitting [until] then, on the clock of [Sitting.endAt]. */
data class OpeningWords(val text: String, val until: Long)

/** With a preparation, [text] is there until the gong. */
fun Sitting.opening(text: String?): OpeningWords? {
    val gong = endAt - minutes * MILLIS_IN_MINUTE
    return text?.let { OpeningWords(it, if (prepared) gong else gong + OPENING_MILLIS) }
}

@Composable
fun Flow<Map<SittingText, SittingTextChoice>>.words(): SittingWords {
    val choices by collectAsState(emptyMap())

    @Composable
    fun shown(text: SittingText): String? =
        choices[text]?.takeIf { it.isShown }?.let { it.own ?: stringResource(text.default) }
    return SittingWords(shown(SittingText.OPENING), shown(SittingText.DEDICATION))
}
