package hu.repassylaszlo.tawa.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PracticeListViewModel @Inject constructor(
    private val practiceRepository: PracticeRepository,
    entryDao: EntryDao,
    private val order: PracticeOrder,
    private val language: LanguageLocale,
) : ViewModel() {
    private val showArchived = MutableStateFlow(false)

    val uiState: StateFlow<PracticeListUiState> =
        combine(
            practiceRepository.observeAll(),
            practiceRepository.reminderSlots,
            showArchived,
            entryDao.observeCountsByPractice(),
            order.places,
        ) { practices, slots, archivedFilter, counts, places ->
            val arranged = compareBy<Practice> { places[it.id] ?: Int.MAX_VALUE }.then(byName(language.current()))
            val (archived, active) = practices.sortedWith(arranged)
                .map { PracticeListItem(it, slots[it.id].orEmpty()) }
                .partition { it.practice.archived }
            PracticeListUiState(
                items = if (archivedFilter) archived else active,
                active = active,
                showArchived = archivedFilter,
                entryCounts = counts.associate { it.practiceId to it.count },
                isLoaded = true,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, PracticeListUiState())

    fun toggleShowArchived() = showArchived.update { !it }

    fun arrange(practiceIds: List<Long>) {
        viewModelScope.launch { order.arrange(practiceIds) }
    }

    fun setArchived(practiceId: Long, archived: Boolean) {
        viewModelScope.launch { practiceRepository.setArchived(practiceId, archived) }
    }

    fun delete(practiceId: Long) {
        viewModelScope.launch { practiceRepository.delete(practiceId) }
    }
}

/** By name through a [Collator]; [String.compareTo] would sort accented and lowercase letters to the end. */
private fun byName(locale: Locale): Comparator<Practice> = Collator.getInstance(locale).let { collator ->
    Comparator { left, right -> collator.compare(left.name, right.name) }
}

/** One practice-list row: the practice and, for its subtitle, its reminder slots. */
data class PracticeListItem(val practice: Practice, val slots: List<ReminderSlot> = emptyList())

data class PracticeListUiState(
    /** What the list shows: the archived ones while [showArchived], otherwise the [active] ones. */
    val items: List<PracticeListItem> = emptyList(),
    /** For everything but the list: this ViewModel is shared, and the archive may be left open on its own tab. */
    val active: List<PracticeListItem> = emptyList(),
    val showArchived: Boolean = false,
    val entryCounts: Map<Long, Int> = emptyMap(),
    /** `false` until the practices are read. */
    val isLoaded: Boolean = false,
)
