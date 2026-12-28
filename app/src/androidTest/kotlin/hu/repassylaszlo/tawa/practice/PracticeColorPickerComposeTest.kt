package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.core.ui.theme.labelRes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val RETIRED_PASTEL_TEAL = 0xFF5DD6C7.toInt()

/** Not [PracticePalette.DEFAULT]. */
private val TARGET_COLOR = PracticeColor.SAGE

/** The colour picker inside the real [PracticeEditorScreen]. */
@RunWith(AndroidJUnit4::class)
class PracticeColorPickerComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var reportedColor: Int = 0

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun setEditorContent(initialColor: Int) {
        reportedColor = initialColor
        composeTestRule.setContent {
            var color by remember { mutableIntStateOf(initialColor) }
            PracticeEditorScreen(
                state = PracticeEditorUiState(name = "Stretch", colorArgb = color),
                actions = PracticeEditorActions(
                    onNameChange = {},
                    onColorChange = {
                        color = it
                        reportedColor = it
                    },
                    onNotesChange = {},
                    onSave = {},
                ),
                onSlotAction = {},
            )
        }
    }

    @Test
    fun theWholePaletteIsOffered() {
        setEditorContent(PracticePalette.DEFAULT)

        PracticePalette.ORDERED.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertExists()
            composeTestRule.onNodeWithContentDescription(text(practiceColor.labelRes.id)).assertExists()
        }
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun selectingAColourReportsItsArgb() {
        setEditorContent(PracticePalette.DEFAULT)

        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(TARGET_COLOR.argb)).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(TARGET_COLOR.argb, reportedColor)
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(TARGET_COLOR.argb)).assertIsSelected()
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(PracticePalette.DEFAULT)).assertIsNotSelected()
    }

    @Test
    fun aPracticeHoldingAnOffPaletteColourShowsItWithoutChangingIt() {
        setEditorContent(RETIRED_PASTEL_TEAL)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertIsSelected()
        assertEquals("opening the editor must not rewrite the practice's colour", RETIRED_PASTEL_TEAL, reportedColor)
    }
}
