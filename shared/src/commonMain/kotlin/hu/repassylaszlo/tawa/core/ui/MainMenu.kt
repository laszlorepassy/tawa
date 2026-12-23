package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Opens the menu around the current screen; what its menu button calls. */
val LocalOpenMenu = staticCompositionLocalOf<() -> Unit> { {} }

/** A notice for the user, under the top bar of the main screens. */
val LocalNotice = staticCompositionLocalOf<@Composable () -> Unit> { {} }

/**
 * The menu that leads to the main screens, over [content]. It opens with the screen's menu button, or with a swipe
 * to the right that starts anywhere but on the edge, which is the system's Back gesture.
 */
@Composable
fun MainMenu(
    selected: MainScreen,
    onSelect: (MainScreen) -> Unit,
    state: DrawerState = rememberDrawerState(DrawerValue.Closed),
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val open: () -> Unit = remember(scope, state) { { scope.launch { state.open() } } }
    val close: () -> Unit = remember(scope, state) { { scope.launch { state.close() } } }
    ModalNavigationDrawer(
        drawerState = state,
        drawerContent = {
            ModalDrawerSheet {
                MenuItems(selected) {
                    close()
                    onSelect(it)
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalOpenMenu provides open, content = content)
    }
    // Only composed while the menu is open, which puts it before the screen's own handlers.
    if (state.targetValue == DrawerValue.Open) BackHandler(onBack = close)
}

@Composable
private fun MenuItems(selected: MainScreen, onSelect: (MainScreen) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.lg)) {
        Text(
            stringResource(Str.app_name),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = Spacing.lg),
            style = MaterialTheme.typography.titleLarge,
        )
        MainScreen.entries.forEach { screen ->
            NavigationDrawerItem(
                label = { Text(stringResource(screen.label)) },
                selected = screen == selected,
                onClick = { onSelect(screen) },
                icon = { Icon(screen.icon, contentDescription = null) },
                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
            )
        }
    }
}
