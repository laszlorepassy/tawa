package hu.repassylaszlo.tawa.portability

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.sqlite.SQLiteException
import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How the last export or import ended. */
sealed interface PortabilityResult {
    /** Whether the data the last import replaced can still be put back. */
    val canUndo: Boolean get() = false

    /** The upper half of the backup page tells about these, and the lower half about the others. */
    val isOfExport: Boolean get() = this == Exported || this == ExportFailed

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

class DataPortabilityViewModel(
    private val exporter: BackupExporter,
    private val importer: BackupImporter,
    private val safetyCopies: SafetyCopies,
) : ViewModel() {
    private val mutableResult = MutableStateFlow<PortabilityResult>(PortabilityResult.Idle)
    val result: StateFlow<PortabilityResult> = mutableResult.asStateFlow()

    private val mutableSafetyCopy = MutableStateFlow(safetyCopies.latest())

    /** The data from before the last import, also after this screen was left. */
    val safetyCopy: StateFlow<SafetyCopy?> = mutableSafetyCopy.asStateFlow()

    private val mutableChosenCopies = MutableStateFlow<List<ChosenCopy>>(emptyList())

    /** The copies in the folder of the weekly backup, newest first; empty where the browser does not keep them there. */
    val chosenCopies: StateFlow<List<ChosenCopy>> = mutableChosenCopies.asStateFlow()

    /** What the last import replaced, as long as this screen lives. */
    private var replaced: String? = null
    private var undoing: Job? = null

    init {
        refreshChosenCopies()
    }

    fun suggestedFileName(): String = exporter.fileName()

    /** Deletes the copy from the folder of the weekly backup; the list is read again after it. */
    fun deleteChosenCopy(copy: ChosenCopy) {
        viewModelScope.launch {
            safetyCopies.deleteChosen(copy.name)
            refreshChosenCopies()
        }
    }

    private fun refreshChosenCopies() {
        viewModelScope.launch { mutableChosenCopies.value = safetyCopies.chosenCopies() }
    }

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
            val present = exporter.buildBackup()
            val presentText = exporter.serialize(present)
            mutableResult.value = import(text) {
                // An empty app has nothing to lose, and must not push out a copy that has something.
                present.practices.isEmpty() || safetyCopies.keep(exporter.fileName(), presentText)
            }
            if (mutableResult.value == PortabilityResult.Imported) replaced = presentText
            mutableSafetyCopy.value = safetyCopies.latest()
            refreshChosenCopies()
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

    /** [putAway] is called when the file has proved good, and only if it returns `true` is anything replaced. */
    private suspend fun import(text: String, putAway: suspend () -> Boolean = { true }): PortabilityResult = try {
        val backup = importer.parseAndValidate(text)
        if (putAway()) {
            importer.replaceAll(backup)
            PortabilityResult.Imported
        } else {
            failed(ImportFailure.NoSafetyCopy)
        }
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
