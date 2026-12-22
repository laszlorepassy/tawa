package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

@Composable
fun PracticeDot(colorArgb: Int, modifier: Modifier = Modifier, alpha: Float = 1f) {
    val stored = Color(colorArgb)
    val painted = practiceColor(colorArgb)
    Box(
        modifier = modifier
            .size(Dimens.PracticeDot)
            .semantics { practiceDotColor = stored }
            .background(painted.copy(alpha = alpha), CircleShape),
    )
}

/** The stored practice colour a [PracticeDot] stands for; a test hook, never announced. */
val PracticeDotColor = SemanticsPropertyKey<Color>("PracticeDotColor")

var SemanticsPropertyReceiver.practiceDotColor by PracticeDotColor
