package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5000L

@HiltViewModel
class StatisticsViewModel @Inject constructor(statisticsDao: StatisticsDao) : ViewModel() {
    /** `null` until the first read. */
    val days: StateFlow<List<PracticeDay>?> = statisticsDao.observeDone().map(::practiceDays)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
}
