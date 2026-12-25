package hu.repassylaszlo.tawa.portability

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.component.SettingsHeader
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataPortabilitySectionHeadingComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun theSectionHeadingIsDisplayedAndDiffersFromTheExportActionsOwnNode() {
        composeTestRule.setContent {
            Column {
                SettingsHeader(stringResource(R.string.portability_section_title))
                TextButton(onClick = {}) { Text(stringResource(R.string.portability_export_action)) }
            }
        }

        val headingText = context.getString(R.string.portability_section_title)
        val exportActionText = context.getString(R.string.portability_export_action)

        composeTestRule.onNodeWithText(headingText).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportActionText).assertIsDisplayed()
        assertNotEquals(
            "the heading and the export action must not collapse onto the same rendered text",
            headingText,
            exportActionText,
        )
    }
}
