package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.LocalOpenMenu
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons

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
