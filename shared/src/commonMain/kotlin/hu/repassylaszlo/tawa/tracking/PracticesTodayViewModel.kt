package hu.repassylaszlo.tawa.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.dao.ReminderOccurrenceDao
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticeRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What has been done today of each active practice, with reminder times or without. */
class PracticesTodayViewModel @Inject constructor(
    practiceRepository: PracticeRepository,
    entryDao: EntryDao,
    occurrenceDao: ReminderOccurrenceDao,
    private val entryWriter: EntryWriter,
    private val dates: CurrentDateSource,
) : ViewModel() {
    /** By the id of the practice. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val rows: StateFlow<Map<Long, TodayPracticeRow>> = dates.dates().flatMapLatest { today ->
        combine(
            practiceRepository.observeAll(),
            practiceRepository.reminderSlots,
            entryDao.observeByDate(today.toString()),
            occurrenceDao.observeUnresolved(),
        ) { practices, slots, entries, unresolved ->
            val snapshot = TodaySnapshot(entries, unresolved, today)
            practices.filterNot { it.archived }
                .associate { it.id to buildTodayPracticeRow(it, slots[it.id].orEmpty(), snapshot) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Done once more: it answers the first time of the day that waits for it. */
    fun finish(row: TodayPracticeRow) {
        val slot = row.slots.find { it.status == EntryStatus.UNKNOWN } ?: return
        viewModelScope.launch {
            val done = InAppEntryStatus.COMPLETED
            entryWriter.answerInApp(row.practiceId, dates.today(), slot.slotId, done, slot.occurrenceId)
        }
    }

    /** Takes the last "done" of the day back. */
    fun takeBack(row: TodayPracticeRow) {
        val slot = row.slots.findLast { it.status == EntryStatus.COMPLETED } ?: return
        viewModelScope.launch {
            entryWriter.clearAnswer(row.practiceId, dates.today(), slot.slotId, slot.occurrenceId)
        }
    }
}
