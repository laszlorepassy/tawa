package hu.repassylaszlo.tawa.portability

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.sqlite.SQLiteException
import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How the last export or import ended. */
sealed interface PortabilityResult {
    /** Whether the data the last import replaced can still be put back. */
    val canUndo: Boolean get() = false

    data object Idle : PortabilityResult
    data object Exported : PortabilityResult
    data object ExportFailed : PortabilityResult

    data object Imported : PortabilityResult {
        override val canUndo = true
    }

    data object ImportUndone : PortabilityResult

    /** Nothing has changed, so it can be tried again. */
    data object UndoFailed : PortabilityResult {
        override val canUndo = true
    }

    /** It [canUndo] the import before this one. */
    data class ImportFailed(val failure: ImportFailure, override val canUndo: Boolean = false) : PortabilityResult
}

class DataPortabilityViewModel @Inject constructor(
    private val exporter: BackupExporter,
    private val importer: BackupImporter,
) : ViewModel() {
    private val mutableResult = MutableStateFlow<PortabilityResult>(PortabilityResult.Idle)
    val result: StateFlow<PortabilityResult> = mutableResult.asStateFlow()

    /** What the last import replaced, as long as this screen lives. */
    private var replaced: String? = null
    private var undoing: Job? = null

    fun suggestedFileName(): String = exporter.fileName()

    fun export(file: PickedFile) {
        viewModelScope.launch {
            val written = file.write(exporter.serialize(exporter.buildBackup()))
            mutableResult.value = if (written) PortabilityResult.Exported else PortabilityResult.ExportFailed
        }
    }

    fun confirmImport(file: PickedFile) {
        viewModelScope.launch {
            val text = file.read()
            if (text == null) {
                mutableResult.value = failed(ImportFailure.UnreadableFile)
                return@launch
            }
            val present = exporter.serialize(exporter.buildBackup())
            mutableResult.value = import(text)
            if (mutableResult.value == PortabilityResult.Imported) replaced = present
        }
    }

    fun undoImport() {
        val text = replaced ?: return
        // A second tap while it runs.
        if (undoing?.isActive == true) return
        undoing = viewModelScope.launch {
            if (import(text) == PortabilityResult.Imported) {
                replaced = null
                mutableResult.value = PortabilityResult.ImportUndone
            } else {
                mutableResult.value = PortabilityResult.UndoFailed
            }
        }
    }

    private suspend fun import(text: String): PortabilityResult = try {
        importer.replaceAll(importer.parseAndValidate(text))
        PortabilityResult.Imported
    } catch (e: BackupException) {
        failed(e.failure)
    } catch (_: SQLiteException) {
        failed(ImportFailure.MalformedFile)
    }

    private fun failed(failure: ImportFailure) = PortabilityResult.ImportFailed(failure, canUndo = replaced != null)

    fun dismissResult() {
        replaced = null
        mutableResult.value = PortabilityResult.Idle
    }
}
