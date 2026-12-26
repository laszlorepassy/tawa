package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.domain.at
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val STOP_TIMEOUT_MILLIS = 5000L

/** The mantras with what was said of them, and all that counts more. */
class MantrasViewModel @Inject constructor(
    private val mantraDao: MantraDao,
    private val counter: MantraCounter,
    private val log: MalaLog,
    private val dateSource: CurrentDateSource,
) : ViewModel() {
    /** `null` until the first read. */
    val mantras: StateFlow<List<MantraStats>?> =
        combine(mantraDao.observePractices(), mantraDao.observeDays(), dateSource.dates(), ::mantraStats)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** All the malas of one mantra, an archived one too. */
    fun total(practiceId: Long): Flow<Int> = mantraDao.observeTotal(practiceId).map { (it ?: 0).coerceAtLeast(0) }

    /** What the page of a practice shows of the times its malas were recorded. */
    fun records(practiceId: Long): Flow<List<ShownMalaRecord>> =
        combine(log.records, dateSource.dates()) { records, today ->
            records.filter { it.practiceId == practiceId }
                .shownOn(today) { Instant.fromEpochMilliseconds(it).at(dateSource.zone()) }
        }

    fun addMala(practiceId: Long) {
        viewModelScope.launch { counter.add(practiceId, dateSource.today(), 1) }
    }

    fun setDay(practiceId: Long, date: LocalDate, malas: Int) {
        viewModelScope.launch { counter.setDay(practiceId, date, malas) }
    }

    fun count(practiceId: Long) {
        viewModelScope.launch { counter.count(practiceId, dateSource.today()) }
    }
}
