package hu.repassylaszlo.tawa.desktop

import androidx.sqlite.SQLiteException
import hu.repassylaszlo.tawa.core.ui.platform.PickedFile
import hu.repassylaszlo.tawa.portability.BackupImporter
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.ImportFailure
import hu.repassylaszlo.tawa.portability.PortabilityResult
import io.mockk.coEvery
import io.mockk.spyk
import io.mockk.verify
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class UndoImportTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class TextFile(private val text: String?) : PickedFile {
        override fun read(): String? = text

        override fun write(text: String): Boolean = false
    }

    private suspend fun DataPortabilityViewModel.await(expected: PortabilityResult) {
        withTimeout(10.seconds) { result.first { it == expected } }
    }

    private suspend fun TestApp.practices() = graph.database.practiceDao().findAllSnapshot().map { it.name }

    /** Runs [test] after a backup without practices was imported over one named "Mine". */
    private fun afterImport(test: suspend (TestApp, BackupImporter, DataPortabilityViewModel) -> Unit) = runBlocking {
        TestApp(folder.root, now = LocalTime.NOON).use { app ->
            val empty = app.graph.exporter.serialize(app.graph.exporter.buildBackup())
            app.addPractice("Mine")
            val importer = spyk(app.graph.importer)
            val viewModel = DataPortabilityViewModel(app.graph.exporter, importer, app.graph.safetyCopies)
            viewModel.confirmImport(TextFile(empty))
            viewModel.await(PortabilityResult.Imported)
            assertEquals(emptyList(), app.practices())
            test(app, importer, viewModel)
        }
    }

    @Test
    fun `what an import replaced can be brought back after the screen was left`() = afterImport { app, _, _ ->
        val later = DataPortabilityViewModel(app.graph.exporter, app.graph.importer, app.graph.safetyCopies)
        val copy = checkNotNull(later.safetyCopy.value)
        assertEquals(TODAY.atTime(LocalTime.NOON), copy.savedAt)

        later.confirmImport(copy.file)
        later.await(PortabilityResult.Imported)
        assertEquals(listOf("Mine"), app.practices())
    }

    @Test
    fun `without room for the copy nothing is imported`() = runBlocking {
        TestApp(folder.root, now = LocalTime.NOON).use { app ->
            val empty = app.graph.exporter.serialize(app.graph.exporter.buildBackup())
            app.addPractice("Mine")
            // A file where the folder should be.
            folder.root.resolve("before-import").writeText("")
            val viewModel = DataPortabilityViewModel(app.graph.exporter, app.graph.importer, app.graph.safetyCopies)
            viewModel.confirmImport(TextFile(empty))
            viewModel.await(PortabilityResult.ImportFailed(ImportFailure.NoSafetyCopy))
            assertEquals(listOf("Mine"), app.practices())
        }
    }

    @Test
    fun `an undo that failed can be tried again`() = afterImport { app, importer, viewModel ->
        coEvery { importer.replaceAll(any()) } throws SQLiteException("busy") coAndThen {
            app.graph.importer.replaceAll(firstArg())
        }
        viewModel.undoImport()
        viewModel.await(PortabilityResult.UndoFailed)
        assertEquals(emptyList(), app.practices())

        viewModel.undoImport()
        viewModel.await(PortabilityResult.ImportUndone)
        assertEquals(listOf("Mine"), app.practices())
    }

    @Test
    fun `a second tap does not undo twice`() = afterImport { app, importer, viewModel ->
        val mayGoOn = CompletableDeferred<Unit>()
        coEvery { importer.replaceAll(any()) } coAnswers {
            mayGoOn.await()
            app.graph.importer.replaceAll(firstArg())
        }
        repeat(2) { viewModel.undoImport() }
        mayGoOn.complete(Unit)
        viewModel.await(PortabilityResult.ImportUndone)
        viewModel.undoImport()
        assertEquals(listOf("Mine"), app.practices())
        // The import and one undo.
        verify(exactly = 2) { importer.parseAndValidate(any()) }
    }

    @Test
    fun `after another file that cannot be imported the first import can still be undone`() =
        afterImport { app, _, viewModel ->
            viewModel.confirmImport(TextFile("not a backup"))
            viewModel.await(PortabilityResult.ImportFailed(ImportFailure.MalformedFile, canUndo = true))
            viewModel.confirmImport(TextFile(null))
            viewModel.await(PortabilityResult.ImportFailed(ImportFailure.UnreadableFile, canUndo = true))
            viewModel.undoImport()
            viewModel.await(PortabilityResult.ImportUndone)
            assertEquals(listOf("Mine"), app.practices())
        }
}
