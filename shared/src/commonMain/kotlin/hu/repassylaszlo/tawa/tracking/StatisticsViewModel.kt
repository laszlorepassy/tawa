package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.StatisticsDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.domain.model.Practice
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5000L

class StatisticsViewModel @Inject constructor(
    statisticsDao: StatisticsDao,
    private val entryDao: EntryDao,
    dateSource: CurrentDateSource,
    private val dayTimes: DayTimes,
) : ViewModel() {
    /** `null` until the first read. */
    val days: StateFlow<List<PracticeDay>?> = statisticsDao.observeDone().map(::practiceDays)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val today: StateFlow<LocalDate> = dateSource.dates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), dateSource.today())

    /** [minutes] by the slot id of the sittings of one practice on one day. */
    fun setMinutes(practiceId: Long, date: LocalDate, minutes: Map<Long, Int>) {
        viewModelScope.launch {
            minutes.forEach { (slotId, length) -> entryDao.correctMinutes(practiceId, "$date", slotId, length) }
        }
    }

    /** [notes] by the slot id of the sittings of one practice on one day; [next] runs when they are written. */
    fun setNotes(practiceId: Long, date: LocalDate, notes: Map<Long, String>, next: () -> Unit) {
        viewModelScope.launch {
            notes.forEach { (slotId, text) ->
                entryDao.setNote(practiceId, "$date", slotId, text.trim().ifEmpty { null })
            }
            next()
        }
    }

    /** How many times a practice that is not timed was done on a day. */
    fun setTimes(practiceId: Long, date: LocalDate, times: Int) {
        viewModelScope.launch { dayTimes.set(practiceId, date, times) }
    }

    /** What was forgotten: the minutes, malas or times of [practice] on [date]. */
    fun add(practice: Practice, date: LocalDate, amount: Int, note: String) {
        viewModelScope.launch { dayTimes.add(practice, date, amount, note) }
    }

    /** The sittings of one practice on one day, by their slot ids. */
    fun delete(practiceId: Long, date: LocalDate, slotIds: List<Long>) {
        viewModelScope.launch { dayTimes.delete(practiceId, date, slotIds) }
    }
}
