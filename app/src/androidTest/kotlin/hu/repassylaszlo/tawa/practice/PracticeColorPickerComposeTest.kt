package hu.repassylaszlo.tawa.practice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.core.ui.theme.labelRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val RETIRED_PASTEL_TEAL = 0xFF5DD6C7.toInt()

private const val MID_SLIDER = 0.5f

/** In the collapsed row, but not [PracticePalette.DEFAULT]. */
private val TARGET_COLOR = PracticeColor.SAGE

/** Not in the collapsed row. */
private val HIDDEN_COLOR = PracticeColor.TAN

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
    fun theExpanderRevealsTheWholePaletteAndFoldsItBackAway() {
        setEditorContent(PracticePalette.DEFAULT)
        PracticePalette.COLLAPSED_REMAINDER.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertDoesNotExist()
        }
        composeTestRule.onNodeWithContentDescription(text(R.string.practice_color_custom)).assertExists()

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_EXPANDER_TEST_TAG).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        PracticePalette.ORDERED.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertExists()
            composeTestRule.onNodeWithContentDescription(text(practiceColor.labelRes.id)).assertExists()
        }

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_EXPANDER_TEST_TAG).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        PracticePalette.COLLAPSED_REMAINDER.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertDoesNotExist()
        }
    }

    @Test
    fun aHiddenPresetIsCarriedByTheLastCircleUntilTheGridIsExpanded() {
        setEditorContent(HIDDEN_COLOR.argb)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertIsSelected()
        PracticePalette.VISIBLE.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertIsNotSelected()
        }
        assertEquals("opening the editor must not rewrite the practice's colour", HIDDEN_COLOR.argb, reportedColor)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_EXPANDER_TEST_TAG).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(HIDDEN_COLOR.argb)).assertIsSelected()
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertIsNotSelected()
    }

    @Test
    fun everyStandardColourIsOfferedAndSelectingOneReportsItsArgb() {
        setEditorContent(PracticePalette.DEFAULT)

        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(TARGET_COLOR.argb)).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(TARGET_COLOR.argb, reportedColor)
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(TARGET_COLOR.argb)).assertIsSelected()
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(PracticePalette.DEFAULT)).assertIsNotSelected()
    }

    @Test
    fun aPracticeHoldingAnOffPaletteColourSelectsTheCustomSwatchWithoutChangingItsColour() {
        setEditorContent(RETIRED_PASTEL_TEAL)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertIsSelected()
        PracticePalette.VISIBLE.forEach { practiceColor ->
            composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(practiceColor.argb)).assertIsNotSelected()
        }
        assertEquals("opening the editor must not rewrite the practice's colour", RETIRED_PASTEL_TEAL, reportedColor)
    }

    @Test
    fun openingTheCustomPickerAndConfirmingReturnsTheMixedColour() {
        setEditorContent(PracticePalette.DEFAULT)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG).assertExists()
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_PREVIEW_TEST_TAG).assertExists()

        setSlider(PRACTICE_COLOR_HUE_SLIDER_TEST_TAG)
        setSlider(PRACTICE_COLOR_SATURATION_SLIDER_TEST_TAG)
        setSlider(PRACTICE_COLOR_BRIGHTNESS_SLIDER_TEST_TAG)
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_CONFIRM_TEST_TAG).performClick()
        composeTestRule.waitForIdle()

        assertNotEquals(
            "confirming a mixed colour must report it, not the colour the picker opened on",
            PracticePalette.DEFAULT,
            reportedColor,
        )
        assertFalse(
            "a freely mixed colour is not expected to land on a preset",
            PracticePalette.contains(reportedColor),
        )
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).assertIsSelected()
    }

    @Test
    fun cancellingTheCustomPickerLeavesTheColourAlone() {
        setEditorContent(TARGET_COLOR.argb)

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG).performScrollTo().performClick()
        setSlider(PRACTICE_COLOR_HUE_SLIDER_TEST_TAG)
        composeTestRule.onNodeWithText(text(R.string.action_cancel)).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG).assertDoesNotExist()
        assertEquals(TARGET_COLOR.argb, reportedColor)
        composeTestRule.onNodeWithTag(practiceColorSwatchTestTag(TARGET_COLOR.argb)).assertIsSelected()
    }

    /** Through its `SetProgress` semantics: where a drag lands depends on the width of the device. */
    private fun setSlider(testTag: String) {
        composeTestRule.onNodeWithTag(testTag)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(MID_SLIDER) }
        composeTestRule.waitForIdle()
    }
}
