package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The presets after the first start, reached from the add-practice editor. */
@Composable
fun PresetsRoute(onDone: () -> Unit, onBack: () -> Unit, viewModel: PresetsViewModel = tawaViewModel()) {
    val present by viewModel.present.collectAsState()
    BackHandler(onBack = onBack)
    PresetsScreen(
        present = present,
        onAdd = {
            viewModel.add(it)
            onDone()
        },
        onBack = onBack,
    )
}

@Composable
fun PresetsScreen(present: Set<PracticePreset>?, onAdd: (Set<PracticePreset>) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(stringResource(Str.presets_title)) },
                navigationIcon = TawaIcons.Close,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        if (present != null) {
            PresetForm(
                present = present,
                onAdd = onAdd,
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }
    }
}
