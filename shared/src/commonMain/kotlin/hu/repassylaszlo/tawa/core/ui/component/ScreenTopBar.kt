@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The top bar of a screen: a glyph that goes back or closes, and the title. [navigationLabel] is the glyph's content
 * description. There is no glyph where [onNavigate] is `null`.
 */
@Suppress("LongParameterList")
@Composable
fun ScreenTopBar(
    title: @Composable () -> Unit,
    navigationIcon: ImageVector,
    navigationLabel: String,
    onNavigate: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    // On a coloured one all of it has the colour of the texts there.
    val content = contentColorFor(containerColor)
    val isColoured = containerColor != MaterialTheme.colorScheme.surface
    TopAppBar(
        title = title,
        navigationIcon = {
            if (onNavigate != null) {
                IconButton(onClick = onNavigate) { Icon(navigationIcon, contentDescription = navigationLabel) }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            titleContentColor = content,
            navigationIconContentColor = if (isColoured) content else Color.Unspecified,
            actionIconContentColor = if (isColoured) content else Color.Unspecified,
        ),
    )
}
