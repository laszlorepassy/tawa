package hu.repassylaszlo.tawa.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

class SyncViewModel(private val sync: Sync) : ViewModel() {
    val isAvailable: Boolean get() = sync.isAvailable
    val status: StateFlow<SyncStatus> get() = sync.status
    val pairing: StateFlow<Pairing?> =
        sync.pairing.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
    val log: StateFlow<List<SyncLogEntry>> =
        sync.log.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val zone get() = sync.log.zone()

    fun clearLog() {
        viewModelScope.launch { sync.log.clear() }
    }

    fun offer() {
        viewModelScope.launch { sync.offer() }
    }

    fun withdraw() {
        viewModelScope.launch { sync.withdraw() }
    }

    fun accept(code: String, onResult: (JoinResult) -> Unit) {
        viewModelScope.launch { onResult(sync.accept(code)) }
    }

    fun unpair() {
        viewModelScope.launch { sync.unpair() }
    }
}
