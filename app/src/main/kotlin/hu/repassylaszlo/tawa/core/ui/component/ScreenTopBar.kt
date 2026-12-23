@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.LocalOpenMenu
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons

/**
 * The top bar of every secondary screen: a glyph that goes back or closes, and the title. [navigationLabel] is the
 * glyph's content description.
 */
@Composable
fun ScreenTopBar(
    title: @Composable () -> Unit,
    navigationIcon: ImageVector,
    navigationLabel: String,
    onNavigate: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = {
            IconButton(onClick = onNavigate) { Icon(navigationIcon, contentDescription = navigationLabel) }
        },
        actions = actions,
    )
}

/** The top bar of a main screen: the menu button, and the title. */
@Composable
fun MenuTopBar(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    ScreenTopBar(
        title = { Text(title) },
        navigationIcon = TawaIcons.Menu,
        navigationLabel = stringResource(R.string.menu_open),
        onNavigate = LocalOpenMenu.current,
        actions = actions,
    )
}
