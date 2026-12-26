package hu.repassylaszlo.tawa.portability

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import hu.repassylaszlo.tawa.core.ui.platform.Storable
import hu.repassylaszlo.tawa.domain.RangeMarkdown
import hu.repassylaszlo.tawa.domain.RangePractice
import hu.repassylaszlo.tawa.practice.PracticeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** The days to export, both included. */
data class ExportRange(val from: LocalDate, val to: LocalDate) : Storable {
    val fileName: String get() = "tawa-${from}_$to.md"
}

/** Everything done in a range of days, archived practices included, as [RangeMarkdown] tables. */
class MarkdownExporter @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val entryDao: EntryDao,
    private val texts: MarkdownTextsFactory,
) {
    suspend fun export(range: ExportRange): String {
        val practices = practiceRepository.observeAll().first().map { practice ->
            val entries = entryDao.findByPracticeIdBetweenDates(practice.id, range.from.toString(), range.to.toString())
            RangePractice(practice.name, practice.practiceType, entries.map { it.toDomain() })
        }
        return RangeMarkdown.format(range.from, range.to, practices, texts.create())
    }
}

class MarkdownExportViewModel @Inject constructor(
    private val exporter: MarkdownExporter,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    fun today(): LocalDate = timeProvider.today()

    /** [onDone] says whether the file was written. */
    fun save(file: PickedFile, range: ExportRange, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(file.write(exporter.export(range))) }
    }

    fun load(range: ExportRange, onReady: (String) -> Unit) {
        viewModelScope.launch { onReady(exporter.export(range)) }
    }
}
