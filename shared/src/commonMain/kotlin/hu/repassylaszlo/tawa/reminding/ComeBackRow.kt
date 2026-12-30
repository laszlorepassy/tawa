package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SingleChoiceDialog
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What can be chosen: off, or after so many missed days. */
private const val FEW_DAYS = 3
private const val A_WEEK = 7
private const val TWO_WEEKS = 14
private val CHOICES = listOf(null, FEW_DAYS, A_WEEK, TWO_WEEKS)

class ComeBackViewModel(private val store: ComeBackStore) : ViewModel() {
    val afterDays = store.afterDays.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun choose(days: Int?) {
        viewModelScope.launch { store.setAfterDays(days) }
    }
}

/** The come-back reminder in Settings. */
@Composable
fun ComeBackRow(viewModel: ComeBackViewModel = tawaViewModel()) {
    val afterDays by viewModel.afterDays.collectAsState()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(Str.settings_come_back)
    SettingsNavigationRow(title = title, subtitle = choiceLabel(afterDays), onClick = { choosing = true })
    SettingsRowDivider()
    if (choosing) {
        SingleChoiceDialog(
            title = title,
            options = CHOICES.map { it to choiceLabel(it) },
            selected = afterDays,
            onSelect = {
                choosing = false
                viewModel.choose(it)
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun choiceLabel(days: Int?): String =
    if (days == null) {
        stringResource(Str.settings_come_back_off)
    } else {
        stringResource(Str.settings_come_back_after, days)
    }
