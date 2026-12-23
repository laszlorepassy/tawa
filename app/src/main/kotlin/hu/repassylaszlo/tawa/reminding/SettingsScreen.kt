package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.portability.DataPortabilitySection

@Composable
fun SettingsRoute(onOpenPresets: () -> Unit) {
    SettingsScreen(general = { GeneralSection(onOpenPresets) })
}

/** The Settings screen. The sections are slots, so a test can draw the screen without Hilt. */
@Composable
fun SettingsScreen(
    general: @Composable () -> Unit,
    sitting: @Composable () -> Unit = { SittingSection() },
    data: @Composable () -> Unit = { DataPortabilitySection() },
) {
    Scaffold(
        topBar = {
            MenuTopBar(stringResource(R.string.menu_settings))
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            item { general() }
            item { sitting() }
            item { data() }
        }
    }
}
