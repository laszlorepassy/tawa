package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.MantraDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.PracticeRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5000L

/** Malas just added from the Mantras screen, as long as the message offers to undo them. */
data class AddedMalas(val practiceId: Long, val date: LocalDate, val malas: Int)

/** What the Mantras screen writes: the counts, and the mantras themselves. */
data class MantraWriters @Inject constructor(
    val counter: MantraCounter,
    val practiceRepository: PracticeRepository,
)

class MantrasViewModel @Inject constructor(
    private val mantraDao: MantraDao,
    private val writers: MantraWriters,
    private val dateSource: CurrentDateSource,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    /** `null` until the first read. */
    val mantras: StateFlow<List<MantraStats>?> =
        combine(mantraDao.observePractices(), mantraDao.observeDays(), dateSource.dates(), ::mantraStats)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val mutableAdded = MutableStateFlow<AddedMalas?>(null)
    val added: StateFlow<AddedMalas?> = mutableAdded.asStateFlow()

    fun add(practiceId: Long, date: LocalDate, malas: Int) {
        viewModelScope.launch {
            writers.counter.add(practiceId, date, malas)
            mutableAdded.value = AddedMalas(practiceId, date, malas)
        }
    }

    fun undo(added: AddedMalas) {
        viewModelScope.launch { writers.counter.add(added.practiceId, added.date, -added.malas) }
    }

    /** The undo offer for [shown] is over; a newer one stays. */
    fun forget(shown: AddedMalas) {
        mutableAdded.compareAndSet(shown, null)
    }

    fun setDay(practiceId: Long, date: LocalDate, malas: Int) {
        // Undoing an earlier addition would change the number just given.
        mutableAdded.value = null
        viewModelScope.launch { writers.counter.setDay(practiceId, date, malas) }
    }

    fun setTotal(practiceId: Long, total: Int) {
        viewModelScope.launch { mantraDao.setTotal(practiceId, total) }
    }

    fun count(practiceId: Long) {
        viewModelScope.launch { writers.counter.count(practiceId, dateSource.today()) }
    }

    fun stepBack(practiceId: Long) {
        viewModelScope.launch { writers.counter.stepBack(practiceId, dateSource.today()) }
    }

    fun reorder(practiceIds: List<Long>) {
        viewModelScope.launch { writers.counter.reorder(practiceIds) }
    }

    /** A mantra without a reminder; one can be given to it in the editor. */
    fun create(name: String, colorArgb: Int) {
        val practice = Practice(
            id = 0,
            name = name,
            colorArgb = colorArgb,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = timeProvider.now(),
            practiceType = PracticeType.COUNT,
        )
        viewModelScope.launch { writers.practiceRepository.create(practice) }
    }

    fun delete(practiceId: Long) {
        viewModelScope.launch { writers.practiceRepository.delete(practiceId) }
    }
}
