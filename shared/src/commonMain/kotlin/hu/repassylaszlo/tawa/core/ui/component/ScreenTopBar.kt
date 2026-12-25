@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The top bar of a screen: a glyph that goes back or closes, and the title. [navigationLabel] is the glyph's content
 * description. There is no glyph where [onNavigate] is `null`.
 */
@Composable
fun ScreenTopBar(
    title: @Composable () -> Unit,
    navigationIcon: ImageVector,
    navigationLabel: String,
    onNavigate: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = {
            if (onNavigate != null) {
                IconButton(onClick = onNavigate) { Icon(navigationIcon, contentDescription = navigationLabel) }
            }
        },
        actions = actions,
    )
}
