package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The Settings screen. What is on it is a slot, because it is not all the same on Windows. */
@Composable
fun SettingsScreen(
    general: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_settings))
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            item { general() }
        }
    }
}
