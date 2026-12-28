package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.labelRes
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

/** Test tags of the picker. */
const val PRACTICE_COLOR_GRID_TEST_TAG = "practice_color_grid"
const val PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG = "practice_color_swatch_custom"

/** Eight columns of 48dp: on a wide window the grid stays together, on a phone the columns share the width. */
private val GRID_MAX_WIDTH = 384.dp

private const val HEX_RADIX = 16
private const val ARGB_DIGITS = 8

fun practiceColorSwatchTestTag(argb: Int): String =
    "practice_color_swatch_" + argb.toUInt().toString(HEX_RADIX).uppercase().padStart(ARGB_DIGITS, '0')

/**
 * The practice colour picker: the colours of the palette in a grid. A practice with a colour mixed by an earlier
 * version keeps it, and it is shown under the grid until another one is chosen.
 */
@Composable
fun PracticeColorPicker(selected: Int, onColorChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        FieldLabel(stringResource(Str.practice_editor_color_label))
        Column(Modifier.widthIn(max = GRID_MAX_WIDTH).selectableGroup().testTag(PRACTICE_COLOR_GRID_TEST_TAG)) {
            PracticePalette.ROWS.forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { color ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            PresetSwatch(color, selected, onColorChange)
                        }
                    }
                }
            }
            if (!PracticePalette.contains(selected)) {
                SwatchBox(
                    selected = true,
                    label = stringResource(Str.practice_color_custom),
                    testTag = PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG,
                    onClick = {},
                ) { SwatchFill(fill = SolidColor(practiceColor(selected)), selected = true) }
            }
        }
    }
}

@Composable
private fun PresetSwatch(practiceColor: PracticeColor, selected: Int, onColorChange: (Int) -> Unit) {
    ColorSwatch(
        argb = practiceColor.argb,
        selected = practiceColor.argb == selected,
        label = stringResource(practiceColor.labelRes),
        testTag = practiceColorSwatchTestTag(practiceColor.argb),
        onClick = { onColorChange(practiceColor.argb) },
    )
}

/** One preset circle. The 44dp box is the touch target; the 24dp dot is the paint. */
@Composable
private fun ColorSwatch(argb: Int, selected: Boolean, label: String, testTag: String, onClick: () -> Unit) {
    SwatchBox(selected = selected, label = label, testTag = testTag, onClick = onClick) {
        SwatchFill(fill = SolidColor(practiceColor(argb)), selected = selected)
    }
}

@Composable
private fun SwatchBox(
    selected: Boolean,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(Dimens.ColorDotTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** The dot itself: 24dp at rest; selected, a 20dp dot inside a 30dp ring in the text colour. */
@Composable
private fun SwatchFill(fill: Brush, selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(Dimens.ColorDotRing)
                .border(Dimens.ColorDotRingStroke, MaterialTheme.colorScheme.onSurface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(Dimens.ColorDotSelected).clip(CircleShape).background(fill))
        }
    } else {
        Box(Modifier.size(Dimens.ColorDot).clip(CircleShape).background(fill))
    }
}
