package hu.repassylaszlo.tawa.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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

@HiltViewModel
class PracticeListViewModel @Inject constructor(
    private val practiceRepository: PracticeRepository,
    entryDao: EntryDao,
    private val language: LanguageLocale,
) : ViewModel() {
    private val showArchived = MutableStateFlow(false)

    val uiState: StateFlow<PracticeListUiState> =
        combine(
            practiceRepository.observeAll(),
            practiceRepository.reminderSlots,
            showArchived,
            entryDao.observeCountsByPractice(),
        ) { practices, slots, archivedFilter, counts ->
            PracticeListUiState(
                items = practices.filter { it.archived == archivedFilter }
                    .sortedWith(byName(language.current()))
                    .map { PracticeListItem(it, slots[it.id].orEmpty()) },
                showArchived = archivedFilter,
                entryCounts = counts.associate { it.practiceId to it.count },
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, PracticeListUiState())

    fun toggleShowArchived() = showArchived.update { !it }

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
    val items: List<PracticeListItem> = emptyList(),
    val showArchived: Boolean = false,
    val entryCounts: Map<Long, Int> = emptyMap(),
)
