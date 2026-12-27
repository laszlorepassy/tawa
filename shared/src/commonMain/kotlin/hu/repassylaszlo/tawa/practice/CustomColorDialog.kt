package hu.repassylaszlo.tawa.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.customColor
import hu.repassylaszlo.tawa.core.ui.theme.hsvOf
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor
import hu.repassylaszlo.tawa.core.ui.theme.practiceColorOn

/** Stops around the hue wheel, enough for the colours between them to be the right ones too. */
const val SPECTRUM_STOPS = 72

const val FULL_TURN_DEGREES = 360f
private const val HEX_RGB_MASK = 0x00FFFFFF
private const val HEX_RADIX = 16
private const val RGB_DIGITS = 6

/** Test tags of the dialog. */
const val PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG = "practice_color_custom_dialog"
const val PRACTICE_COLOR_CUSTOM_PREVIEW_TEST_TAG = "practice_color_custom_preview"
const val PRACTICE_COLOR_HUE_SLIDER_TEST_TAG = "practice_color_hue_slider"
const val PRACTICE_COLOR_CUSTOM_CONFIRM_TEST_TAG = "practice_color_custom_confirm"

/**
 * The colours the dialog offers, painted as the app paints them on the present theme, so that none is shown that cannot
 * be chosen. Red is at both ends: a sweep closes without a seam.
 */
@Composable
fun hueSpectrum(): List<Color> {
    val ground = MaterialTheme.colorScheme.surfaceContainer
    return remember(ground) { hueSpectrumOn(ground) }
}

internal fun hueSpectrumOn(ground: Color): List<Color> =
    List(SPECTRUM_STOPS + 1) { practiceColorOn(customColor(it * FULL_TURN_DEGREES / SPECTRUM_STOPS), ground) }

/** The picker of a custom colour: a slider for the hue and a preview dot. Until it is moved, the colour stays. */
@Composable
fun CustomColorDialog(initialArgb: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var hue by rememberSaveable { mutableFloatStateOf(hsvOf(initialArgb).hue) }
    var chosen by rememberSaveable { mutableIntStateOf(initialArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG),
        title = { Text(stringResource(Str.practice_editor_color_custom_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CustomColorPreview(argb = chosen)
                GradientSlider(
                    label = stringResource(Str.practice_editor_color_hue),
                    fraction = hue / FULL_TURN_DEGREES,
                    trackColors = hueSpectrum(),
                    testTag = PRACTICE_COLOR_HUE_SLIDER_TEST_TAG,
                    onFractionChange = {
                        hue = it * FULL_TURN_DEGREES
                        chosen = customColor(hue)
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(chosen) },
                modifier = Modifier.testTag(PRACTICE_COLOR_CUSTOM_CONFIRM_TEST_TAG),
            ) {
                Text(stringResource(Str.practice_editor_color_custom_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Str.action_cancel)) }
        },
    )
}

@Composable
private fun CustomColorPreview(argb: Int) {
    val shown = practiceColor(argb)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PRACTICE_COLOR_CUSTOM_PREVIEW_TEST_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.PickerPreview)
                .clip(CircleShape)
                .background(shown),
        )
        // Of the colour beside it, which the light theme makes darker. Hex digits are the same in every language.
        Text(
            text = "#" + (shown.toArgb() and HEX_RGB_MASK).toString(HEX_RADIX).uppercase().padStart(RGB_DIGITS, '0'),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** [fraction] is `0f..1f`. */
@Composable
private fun GradientSlider(
    label: String,
    fraction: Float,
    trackColors: List<Color>,
    testTag: String,
    onFractionChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.padding(top = Spacing.md)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.PickerTrack)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(trackColors)),
            )
            Slider(
                value = fraction,
                onValueChange = onFractionChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
                    .testTag(testTag),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
        }
    }
}
