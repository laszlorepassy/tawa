package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Wider than this the rows would be hard to follow from one end to the other. */
private val PAGE_MAX_WIDTH = 840.dp

/** Keeps a page in the middle of a wide window. */
@Composable
fun PageWidth(content: @Composable () -> Unit) = Surface(color = MaterialTheme.colorScheme.background) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxSize()) { content() }
    }
}
