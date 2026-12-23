package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.LocalOpenMenu
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The top bar of a main screen: the menu button, and the title. */
@Composable
fun MenuTopBar(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    ScreenTopBar(
        title = { Text(title) },
        navigationIcon = TawaIcons.Menu,
        navigationLabel = stringResource(Str.menu_open),
        onNavigate = LocalOpenMenu.current,
        actions = actions,
    )
}
