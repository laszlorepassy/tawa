package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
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
                val drag = unusedDrag(down.id)
                if (drag != null && abs(drag.x) >= distance && abs(drag.x) > abs(drag.y)) {
                    latest(if (drag.x < 0) 1 else -1)
                }
            }
        }
    }
}

/** How far the pointer [id] is dragged until it is lifted; `null` if the content has used any of it. */
private suspend fun AwaitPointerEventScope.unusedDrag(id: PointerId): Offset? {
    var drag = Offset.Zero
    var isUsed = false
    var change = changeOf(id)
    while (change != null && change.pressed) {
        if (change.isConsumed) isUsed = true
        drag += change.position - change.previousPosition
        change = changeOf(id)
    }
    return drag.takeUnless { isUsed }
}

private suspend fun AwaitPointerEventScope.changeOf(id: PointerId): PointerInputChange? =
    awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == id }
