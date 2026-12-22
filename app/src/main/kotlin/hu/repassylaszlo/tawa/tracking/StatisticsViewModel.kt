package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5000L

/** Malas just added from the Statistics tab, as long as they can be undone. */
data class AddedMalas(val practiceId: Long, val date: LocalDate, val slotId: Long, val malas: Int)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val statisticsDao: StatisticsDao,
    private val entryWriter: EntryWriter,
    private val dateSource: CurrentDateSource,
) : ViewModel() {
    /** `null` until the first read, like [practices]. */
    val days: StateFlow<List<PracticeDay>?> = statisticsDao.observeDone().map(::practiceDays)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val practices: StateFlow<List<MantraStats>?> =
        combine(statisticsDao.observePractices(), statisticsDao.observeDays(), dateSource.dates(), ::mantraStats)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val mutableAdded = MutableStateFlow<AddedMalas?>(null)
    val added: StateFlow<AddedMalas?> = mutableAdded.asStateFlow()

    fun add(practiceId: Long, malas: Int) {
        viewModelScope.launch {
            val date = dateSource.today()
            mutableAdded.value = AddedMalas(practiceId, date, entryWriter.addExtra(practiceId, date, malas), malas)
        }
    }

    fun undo(added: AddedMalas) {
        viewModelScope.launch { entryWriter.clearAnswer(added.practiceId, added.date, added.slotId) }
    }

    /** The undo offer for [shown] is over; a newer one stays. */
    fun forget(shown: AddedMalas) {
        mutableAdded.compareAndSet(shown, null)
    }

    fun setTotal(practiceId: Long, total: Int) {
        viewModelScope.launch { statisticsDao.setTotal(practiceId, total) }
    }
}
