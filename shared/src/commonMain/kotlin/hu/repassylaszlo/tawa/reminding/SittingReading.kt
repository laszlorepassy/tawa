package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The dedication opens by itself when this much is left. */
private const val LAST_MILLIS = 60_000L

/** So far a finger goes on past the end of an open text to close it. */
private val PAST_END = 64.dp

/** So many notches of the mouse wheel do the same. */
private const val PAST_END_NOTCHES = 3
private val TOGGLE_ICON = 20.dp

/** The texts of the running sitting: its [words], the [open] one, and [onOpen], where `null` closes it. */
data class SittingReading(
    val words: SittingWords = SittingWords(),
    val open: SittingText? = null,
    val onOpen: (SittingText?) -> Unit = {},
) {
    /** What can be read, in the order of the sitting. */
    val texts: List<Pair<SittingText, String>> = listOfNotNull(
        words.opening?.let { SittingText.OPENING to it },
        words.dedication?.let { SittingText.DEDICATION to it },
    )

    /**
     * Whether it is time for the dedication, with [leftMillis] to go of [minutes]. In a sitting of one minute it would
     * take the place of the opening at once, so there it never is.
     */
    fun isDedicationDue(leftMillis: Long, minutes: Int): Boolean =
        words.dedication != null && minutes > 1 && leftMillis in 1..LAST_MILLIS
}

/**
 * A link for each of [texts], and below its link the [open] one, which scrolls if there is no room for it. Its link
 * closes it, and so does going on past its end.
 */
@Composable
internal fun ColumnScope.SittingTexts(
    texts: List<Pair<SittingText, String>>,
    open: SittingText?,
    onOpen: (SittingText?) -> Unit,
) {
    if (texts.isEmpty()) return
    // The links belong together, however far apart the rest of the screen is.
    Column(
        modifier = if (open != null) Modifier.weight(1f, fill = false) else Modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        texts.forEach { (text, wording) ->
            key(text) {
                TextToggle(text, text == open, onToggle = { onOpen(text.takeUnless { it == open }) })
                if (text == open) OpenText(wording, onClose = { onOpen(null) }, Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
private fun OpenText(wording: String, onClose: () -> Unit, modifier: Modifier) {
    val scroll = rememberScrollState()
    val close by rememberUpdatedState(onClose)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .onPastEnd(scroll) { close() }
            .verticalScroll(scroll)
            .padding(horizontal = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SittingWordsText(wording, style = MaterialTheme.typography.titleLarge)
    }
}

/** Calls [action] when a finger or the wheel goes on past the end of [scroll]. A fling that arrives there does not. */
private fun Modifier.onPastEnd(scroll: ScrollState, action: () -> Unit) = pointerInput(scroll) {
    val enough = PAST_END.toPx()
    awaitPointerEventScope {
        var past = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.first()
            val isTouch = change.type == PointerType.Touch
            val step = when {
                event.type == PointerEventType.Scroll -> change.scrollDelta.y * enough / PAST_END_NOTCHES
                isTouch -> -change.positionChange().y
                else -> 0f
            }
            val isLifted = isTouch && !change.pressed
            past = if (scroll.canScrollForward || isLifted) 0f else (past + step).coerceAtLeast(0f)
            if (past >= enough) {
                past = 0f
                action()
            }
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
