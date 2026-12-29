package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.MenuPage
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** From this width on the navigation is at the side of the window, not under it. */
private val RAIL_MIN_WIDTH = 600.dp

/** Goes back to the page "More" from a screen that was opened there; `null` on the screens of the bar. */
val LocalBackToMore = staticCompositionLocalOf<(() -> Unit)?> { null }

/** A notice for the user, under the top bar of the main screens. */
val LocalNotice = staticCompositionLocalOf<@Composable () -> Unit> { {} }

private class NavigationEntry(val label: Str, val icon: ImageVector, val isSelected: Boolean, val onClick: () -> Unit)

/**
 * The navigation, always in sight: a bar under [content], or a rail beside it in a wide window. [selected] is `null` on
 * the page "More". [swipes] is whether a sideways swipe turns to the next screen of the bar: it is off for a page that
 * the bar only marks, such as a practice opened from the list.
 */
@Composable
fun MainNavigation(
    selected: MainScreen?,
    onSelect: (MainScreen) -> Unit,
    onMore: () -> Unit,
    swipes: Boolean = true,
    content: @Composable () -> Unit,
) {
    val pages = MainScreen.entries.filterNot { it.isUnderMore }
    val entries = pages.map { screen ->
        NavigationEntry(screen.label, screen.icon, screen == selected) { onSelect(screen) }
    } + NavigationEntry(Str.menu_more, TawaIcons.More, selected == null || selected.isUnderMore, onMore)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= RAIL_MIN_WIDTH
        val besideRail = if (isWide) {
            NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start)
        } else {
            WindowInsets(0)
        }
        // The content keeps its place, and so its state, when the bar goes away or the window becomes wide.
        Row {
            if (isWide) SideRail(entries)
            // A sideways swipe turns to the next screen of the bar; the others are reached from "More" only.
            val page = selected?.takeIf { swipes && it in pages }
            Scaffold(
                modifier = Modifier.weight(1f).consumeWindowInsets(besideRail),
                bottomBar = { if (!isWide) BottomBar(entries) },
                contentWindowInsets = WindowInsets(0),
            ) { padding ->
                val swipe = if (!isWide && page != null) {
                    Modifier.pageSwipe { step -> pages.getOrNull(pages.indexOf(page) + step)?.let(onSelect) }
                } else {
                    Modifier
                }
                Box(Modifier.padding(padding).consumeWindowInsets(padding).then(swipe)) { content() }
            }
        }
    }
}

@Composable
private fun BottomBar(entries: List<NavigationEntry>) = NavigationBar {
    entries.forEach { entry ->
        NavigationBarItem(
            selected = entry.isSelected,
            onClick = entry.onClick,
            icon = { Icon(entry.icon, contentDescription = null) },
            label = { EntryLabel(entry) },
        )
    }
}

@Composable
private fun SideRail(entries: List<NavigationEntry>) = NavigationRail(Modifier.padding(horizontal = Spacing.xs)) {
    Spacer(Modifier.height(Spacing.md))
    entries.forEach { entry ->
        NavigationRailItem(
            selected = entry.isSelected,
            onClick = entry.onClick,
            icon = { Icon(entry.icon, contentDescription = null) },
            label = { EntryLabel(entry) },
        )
    }
}

/** The places in the bar do not grow with the text, so their names stop growing before they would be cut off. */
private const val LARGEST_LABEL_SCALE = 1f

@Composable
private fun EntryLabel(entry: NavigationEntry) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(LARGEST_LABEL_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        Text(stringResource(entry.label), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** The page "More": the way to the screens that are not in the bar, and to where the app can be thanked for. */
@Composable
fun MoreScreen(hasSync: Boolean, onSelect: (MainScreen) -> Unit) = MenuPage(stringResource(Str.menu_more)) {
    val links = LocalUriHandler.current
    val screens = MainScreen.entries.filter { it.isUnderMore && (hasSync || it != MainScreen.SYNC) }
    screens.forEach { screen ->
        if (screen == MainScreen.ABOUT) {
            SettingsNavigationRow(
                stringResource(Str.about_cookie),
                onClick = { links.openUri(COOKIE_URL) },
                icon = TawaIcons.Cookie,
            )
            SettingsRowDivider()
        }
        SettingsNavigationRow(stringResource(screen.label), onClick = { onSelect(screen) }, icon = screen.icon)
        if (screen != screens.last()) SettingsRowDivider()
    }
}
