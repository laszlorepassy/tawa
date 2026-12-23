package hu.repassylaszlo.tawa.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.UpdateCheck
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notice about a new version, and its switch in Settings. */
class UpdateViewModel @Inject constructor(private val updates: Updates) : ViewModel() {
    val check: StateFlow<UpdateCheck> = updates.check.stateIn(viewModelScope, SharingStarted.Eagerly, UpdateCheck())

    fun look(installed: LocalDate?) {
        viewModelScope.launch { updates.look(installed) }
    }

    fun setOn(isOn: Boolean) {
        viewModelScope.launch { updates.setOn(isOn) }
    }

    fun dismiss(version: LocalDate) {
        viewModelScope.launch { updates.dismiss(version) }
    }
}
