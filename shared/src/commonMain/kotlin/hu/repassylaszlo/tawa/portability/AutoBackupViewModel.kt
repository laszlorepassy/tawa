package hu.repassylaszlo.tawa.portability

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class AutoBackupViewModel @Inject constructor(private val autoBackup: AutoBackup) : ViewModel() {
    val state: Flow<AutoBackupState> = autoBackup.state

    fun choose(address: String) {
        viewModelScope.launch { autoBackup.choose(address) }
    }

    fun turnOff() {
        viewModelScope.launch { autoBackup.turnOff() }
    }
}
