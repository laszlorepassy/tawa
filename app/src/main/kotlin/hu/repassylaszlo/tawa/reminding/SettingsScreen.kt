package hu.repassylaszlo.tawa.reminding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.TabTopBar
import hu.repassylaszlo.tawa.portability.DataPortabilitySection

@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenPresets: () -> Unit) {
    BackHandler(onBack = onBack)
    SettingsScreen(general = { GeneralSection(onOpenPresets) })
}

/** The Settings tab. The sections are slots, so a test can draw the screen without Hilt. */
@Composable
fun SettingsScreen(
    general: @Composable () -> Unit,
    sitting: @Composable () -> Unit = { SittingSection() },
    data: @Composable () -> Unit = { DataPortabilitySection() },
) {
    Scaffold(
        topBar = {
            TabTopBar(stringResource(R.string.tab_settings))
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            item { general() }
            item { sitting() }
            item { data() }
        }
    }
}
