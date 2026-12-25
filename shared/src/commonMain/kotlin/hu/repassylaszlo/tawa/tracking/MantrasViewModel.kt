package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5000L

/** The mantras with what was said of them, and all that counts more. */
class MantrasViewModel @Inject constructor(
    mantraDao: MantraDao,
    private val counter: MantraCounter,
    private val dateSource: CurrentDateSource,
) : ViewModel() {
    /** `null` until the first read. */
    val mantras: StateFlow<List<MantraStats>?> =
        combine(mantraDao.observePractices(), mantraDao.observeDays(), dateSource.dates(), ::mantraStats)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun addMala(practiceId: Long) {
        viewModelScope.launch { counter.add(practiceId, dateSource.today(), 1) }
    }

    fun setDay(practiceId: Long, date: LocalDate, malas: Int) {
        viewModelScope.launch { counter.setDay(practiceId, date, malas) }
    }

    fun count(practiceId: Long) {
        viewModelScope.launch { counter.count(practiceId, dateSource.today()) }
    }

    fun stepBack(practiceId: Long) {
        viewModelScope.launch { counter.stepBack(practiceId, dateSource.today()) }
    }
}
