package hu.repassylaszlo.tawa.portability

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.core.data.dao.EntryDao
import hu.repassylaszlo.tawa.core.data.mapper.toDomain
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.domain.RangeMarkdown
import hu.repassylaszlo.tawa.domain.RangePractice
import hu.repassylaszlo.tawa.practice.PracticeRepository
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The days to export, both included. */
data class ExportRange(val from: LocalDate, val to: LocalDate) : java.io.Serializable {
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

@HiltViewModel
class MarkdownExportViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exporter: MarkdownExporter,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    fun today(): LocalDate = timeProvider.today()

    /** [onDone] says whether the file was written. */
    fun save(uri: Uri, range: ExportRange, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(write(uri, exporter.export(range))) }
    }

    fun load(range: ExportRange, onReady: (String) -> Unit) {
        viewModelScope.launch { onReady(exporter.export(range)) }
    }

    /** `"wt"`: overwriting a longer file must not leave its end behind. */
    private fun write(uri: Uri, markdown: String): Boolean = try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(markdown.toByteArray()) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
