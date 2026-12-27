package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.core.ui.theme.PracticePalette
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.labelRes
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

/** Seven cells of 44dp fit a 360dp wide phone; on a narrower one the row wraps. */
private const val CELLS_PER_ROW = 7

/** Test tags of the picker. */
const val PRACTICE_COLOR_GRID_TEST_TAG = "practice_color_grid"
const val PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG = "practice_color_swatch_custom"
const val PRACTICE_COLOR_EXPANDER_TEST_TAG = "practice_color_expander"

private const val HEX_RADIX = 16
private const val ARGB_DIGITS = 8

fun practiceColorSwatchTestTag(argb: Int): String =
    "practice_color_swatch_" + argb.toUInt().toString(HEX_RADIX).uppercase().padStart(ARGB_DIGITS, '0')

/**
 * The practice colour picker: one row of presets and the custom colour, and a "More" button that opens the whole
 * palette.
 */
@Composable
fun PracticeColorPicker(selected: Int, onColorChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showCustomPicker by rememberSaveable { mutableStateOf(false) }

    // A selected colour that is not among the visible presets shows on the last circle.
    val shownPresets = if (expanded) PracticePalette.ORDERED else PracticePalette.VISIBLE
    val lastCircleCarriesSelection = shownPresets.none { it.argb == selected }

    Column(modifier = modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        FieldLabel(stringResource(Str.practice_editor_color_label))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .testTag(PRACTICE_COLOR_GRID_TEST_TAG),
            itemVerticalAlignment = Alignment.CenterVertically,
            maxItemsInEachRow = CELLS_PER_ROW,
        ) {
            PracticePalette.VISIBLE.forEach { PresetSwatch(it, selected, onColorChange) }
            // Before the presets the expander adds, so this circle does not move when they appear.
            CustomColorSwatch(
                argb = selected,
                selected = lastCircleCarriesSelection,
                onClick = { showCustomPicker = true },
            )
            ColorPickerExpander(expanded = expanded, onToggle = { expanded = !expanded })
            if (expanded) {
                PracticePalette.COLLAPSED_REMAINDER.forEach { PresetSwatch(it, selected, onColorChange) }
            }
        }
    }

    if (showCustomPicker) {
        CustomColorDialog(
            initialArgb = selected,
            onConfirm = {
                showCustomPicker = false
                onColorChange(it)
            },
            onDismiss = { showCustomPicker = false },
        )
    }
}

@Composable
private fun ColorPickerExpander(expanded: Boolean, onToggle: () -> Unit) {
    val labelRes = if (expanded) {
        Str.practice_editor_color_show_fewer
    } else {
        Str.practice_editor_color_show_more
    }
    TextButton(
        onClick = onToggle,
        modifier = Modifier.heightIn(min = Dimens.ColorDotTouchTarget).testTag(PRACTICE_COLOR_EXPANDER_TEST_TAG),
    ) {
        Text(
            stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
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

/**
 * The custom colour: the hue wheel while it is not selected, and the chosen colour, ringed like a preset, when it is.
 */
@Composable
private fun CustomColorSwatch(argb: Int, selected: Boolean, onClick: () -> Unit) {
    val spectrum = hueSpectrum()
    SwatchBox(
        selected = selected,
        label = stringResource(Str.practice_color_custom),
        testTag = PRACTICE_COLOR_CUSTOM_SWATCH_TEST_TAG,
        onClick = onClick,
    ) {
        SwatchFill(
            fill = if (selected) SolidColor(practiceColor(argb)) else Brush.sweepGradient(spectrum),
            selected = selected,
        )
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
