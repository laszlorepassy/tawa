package hu.repassylaszlo.tawa.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.LocalBackToMore
import hu.repassylaszlo.tawa.core.ui.LocalNotice
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The top bar of a main screen, with a way back if it was opened from "More", and the notice there may be under it. */
@Composable
fun MenuTopBar(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Column {
        ScreenTopBar(
            title = { Text(title) },
            navigationIcon = TawaIcons.ChevronStart,
            navigationLabel = stringResource(Str.action_back),
            onNavigate = LocalBackToMore.current,
            actions = actions,
        )
        LocalNotice.current()
    }
}

/** A main screen that is a list of rows, like the page "More". */
@Composable
fun MenuPage(title: String, content: @Composable () -> Unit) = Scaffold(topBar = { MenuTopBar(title) }) { padding ->
    Column(
        Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
    ) {
        content()
    }
}
