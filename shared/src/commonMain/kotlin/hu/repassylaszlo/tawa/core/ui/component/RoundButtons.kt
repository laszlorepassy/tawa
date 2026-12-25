package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val ICON_SIZE = 20.dp

/** What a row can do with one tap. Painted 40dp, 48dp to touch. [isOn] fills it: it is done. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, isOn: Boolean = false, onClick: () -> Unit) {
    val glyph = @Composable { Icon(icon, contentDescription = description, modifier = Modifier.size(ICON_SIZE)) }
    if (isOn) FilledIconButton(onClick) { glyph() } else OutlinedIconButton(onClick) { glyph() }
}

/** A [RoundIconButton] with a very short [text] in it, such as "+1"; the [description] is read out instead. */
@Composable
fun RoundTextButton(text: String, description: String, onClick: () -> Unit) {
    OutlinedIconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Text(text, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
