package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Between two rows of a list of practices, so that each ground is seen as one of its own. */
val PracticeRowGap = 2.dp

/** Lighter than this the scheme is the light one. */
private const val LIGHT_LUMINANCE = 0.5f

/**
 * The ground of a practice in a list: pale green once its daily goal is met, white until then. In the dark scheme the
 * white is a grey a little lighter than the screen.
 */
@Composable
fun practiceRowGround(isDone: Boolean): Color {
    val scheme = MaterialTheme.colorScheme
    return when {
        isDone -> scheme.secondaryContainer
        scheme.background.luminance() > LIGHT_LUMINANCE -> scheme.surfaceContainerLowest
        else -> scheme.surfaceContainer
    }
}

/** Puts [practiceRowGround] behind a row. It goes before a `clickable`, whose ripple it would hide. */
@Composable
fun Modifier.practiceRow(isDone: Boolean): Modifier = background(practiceRowGround(isDone))
