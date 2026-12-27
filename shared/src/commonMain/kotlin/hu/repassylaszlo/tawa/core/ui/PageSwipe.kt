package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How far a finger has to go sideways for it to be a page turn. */
private val PAGE_SWIPE_DISTANCE = 96.dp

/**
 * A sideways drag over the content that turns the page: [onSwipe] gets `1` for a drag to the left (the next page) and
 * `-1` for one to the right (the previous page).
 *
 * It listens in the final pass, after the content has had its events. A drag that the content has used, such as a row
 * swiped away, a list or a chart scrolled sideways, or a list scrolled up or down, is not a page turn; nor is a tap.
 */
@Composable
fun Modifier.pageSwipe(onSwipe: (Int) -> Unit): Modifier {
    val latest by rememberUpdatedState(onSwipe)
    val distance = with(LocalDensity.current) { PAGE_SWIPE_DISTANCE.toPx() }
    return pointerInput(distance) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent(PointerEventPass.Final).changes
                    .firstOrNull { it.pressed && !it.previousPressed } ?: continue
                var dx = 0f
                var dy = 0f
                var isUsed = false
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes
                        .firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.isConsumed) isUsed = true
                    dx += change.position.x - change.previousPosition.x
                    dy += change.position.y - change.previousPosition.y
                }
                if (!isUsed && abs(dx) >= distance && abs(dx) > abs(dy)) latest(if (dx < 0) 1 else -1)
            }
        }
    }
}
