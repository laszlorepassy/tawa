package hu.repassylaszlo.tawa.portability

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val HOST_TAG = "portability-result-host"

@RunWith(AndroidJUnit4::class)
class PortabilityResultMessageComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun renderedTexts(): List<String> = composeTestRule.onNodeWithTag(HOST_TAG).onChildren()
        .fetchSemanticsNodes().flatMap { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        .map { it.text }

    @Test
    fun everyResultHasItsOwnDismissibleMessageAndIdleHasNone() {
        var result by mutableStateOf<PortabilityResult>(PortabilityResult.Idle)
        composeTestRule.setContent {
            Column(Modifier.testTag(HOST_TAG)) { PortabilityResultMessage(result, onUndoImport = {}, onDismiss = {}) }
        }
        assertEquals(emptyList<String>(), renderedTexts())

        mapOf(
            PortabilityResult.Exported to context.getString(R.string.portability_export_success),
            PortabilityResult.ExportFailed to context.getString(R.string.portability_export_failed),
            PortabilityResult.Imported to context.getString(R.string.portability_import_success),
            PortabilityResult.ImportUndone to context.getString(R.string.portability_import_undone),
            PortabilityResult.UndoFailed to context.getString(R.string.portability_import_undo_failed),
            PortabilityResult.ImportFailed(ImportFailure.UnreadableFile) to
                context.getString(R.string.portability_import_error_unreadable_file),
            PortabilityResult.ImportFailed(ImportFailure.MalformedFile) to
                context.getString(R.string.portability_import_error_malformed_file),
            PortabilityResult.ImportFailed(ImportFailure.MalformedFile, canUndo = true) to
                context.getString(R.string.portability_import_error_malformed_file),
            PortabilityResult.ImportFailed(ImportFailure.UnsupportedVersion(fileVersion = 99)) to
                context.getString(R.string.portability_import_error_unsupported_version, 99),
            PortabilityResult.ImportFailed(ImportFailure.NoSafetyCopy) to
                context.getString(R.string.portability_import_error_no_safety_copy),
        ).forEach { (shown, message) ->
            result = shown
            composeTestRule.waitForIdle()
            val undo = listOf(context.getString(R.string.portability_import_undo))
                .filter { shown.canUndo }
            assertEquals(
                (undo + message + context.getString(R.string.action_dismiss)).toSet(),
                renderedTexts().toSet(),
            )
        }
    }
}
