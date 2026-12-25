package hu.repassylaszlo.tawa.reminding

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.component.CARDS_MAX_WIDTH
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.tracking.ExactAlarmNotice

/** A timer alone, for who does not want to keep a record: it only remembers how it was last set up. */
@Composable
fun FreeTimerPage(
    sittings: SittingViewModel,
    signal: SignalSettings,
    onBack: () -> Unit,
    viewModel: SittingSettingsViewModel = tawaViewModel(),
) {
    val setups by viewModel.setups.collectAsState()
    val name = stringResource(Str.timer_open_practice)
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(name) },
                navigationIcon = TawaIcons.ChevronStart,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        CardPage(Modifier.padding(padding)) {
            Text(
                stringResource(Str.free_timer_unrecorded),
                modifier = Modifier.widthIn(max = CARDS_MAX_WIDTH).fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExactAlarmNotice()
            TimerSetupCard(
                setupKey = FREE_SETUP_KEY,
                minutes = setups.freeMinutes,
                signal = signal,
                onMinutes = { viewModel.change(FREE_SETUP_KEY, SetupChoices(minutes = it)) },
                onBegin = { sittings.startFree(name) },
            )
        }
    }
}
