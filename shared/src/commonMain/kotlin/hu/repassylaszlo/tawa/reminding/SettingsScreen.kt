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
import hu.repassylaszlo.tawa.portability.DataPortabilitySection

/** The Settings screen. The sections are slots, because the first three are not the same on Windows. */
@Composable
fun SettingsScreen(
    general: @Composable () -> Unit,
    sitting: @Composable () -> Unit,
    sync: @Composable () -> Unit = {},
    data: @Composable () -> Unit = { DataPortabilitySection() },
) {
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(Str.menu_settings))
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            item { general() }
            item { sitting() }
            item { sync() }
            item { data() }
        }
    }
}
