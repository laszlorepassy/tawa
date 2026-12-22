package hu.repassylaszlo.tawa.portability

import android.content.Context
import android.database.SQLException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How the last export or import ended. */
sealed interface PortabilityResult {
    data object Idle : PortabilityResult
    data object Exported : PortabilityResult
    data object ExportFailed : PortabilityResult

    /** The data the import replaced can still be put back. */
    data object Imported : PortabilityResult
    data object ImportUndone : PortabilityResult
    data class ImportFailed(val failure: ImportFailure) : PortabilityResult
}

@HiltViewModel
class DataPortabilityViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exporter: BackupExporter,
    private val importer: BackupImporter,
) : ViewModel() {
    private val mutableResult = MutableStateFlow<PortabilityResult>(PortabilityResult.Idle)
    val result: StateFlow<PortabilityResult> = mutableResult.asStateFlow()

    /** What the last import replaced, as long as this screen lives. */
    private var replaced: String? = null

    fun suggestedFileName(): String = exporter.fileName()

    fun export(uri: Uri) {
        viewModelScope.launch {
            val written = write(uri, exporter.serialize(exporter.buildBackup()))
            mutableResult.value = if (written) PortabilityResult.Exported else PortabilityResult.ExportFailed
        }
    }

    fun confirmImport(uri: Uri) {
        viewModelScope.launch {
            val text = read(uri)
            if (text == null) {
                mutableResult.value = PortabilityResult.ImportFailed(ImportFailure.UnreadableFile)
                return@launch
            }
            val present = exporter.serialize(exporter.buildBackup())
            mutableResult.value = import(text)
            if (mutableResult.value == PortabilityResult.Imported) replaced = present
        }
    }

    fun undoImport() {
        val text = replaced ?: return
        replaced = null
        viewModelScope.launch {
            val undone = import(text)
            mutableResult.value = if (undone == PortabilityResult.Imported) PortabilityResult.ImportUndone else undone
        }
    }

    private suspend fun import(text: String): PortabilityResult = try {
        importer.replaceAll(importer.parseAndValidate(text))
        PortabilityResult.Imported
    } catch (e: MalformedBackupException) {
        PortabilityResult.ImportFailed(e.failure)
    } catch (e: UnsupportedBackupVersionException) {
        PortabilityResult.ImportFailed(e.failure)
    } catch (_: SQLException) {
        PortabilityResult.ImportFailed(ImportFailure.MalformedFile)
    }

    /** A document provider may refuse with either exception, long after the file was picked. */
    private fun read(uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private fun write(uri: Uri, json: String): Boolean = try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun dismissResult() {
        replaced = null
        mutableResult.value = PortabilityResult.Idle
    }
}
