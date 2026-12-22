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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.theme.Dimens
import hu.repassylaszlo.tawa.core.ui.theme.Hsv
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import hu.repassylaszlo.tawa.core.ui.theme.hsvOf
import hu.repassylaszlo.tawa.core.ui.theme.practiceBandColor
import hu.repassylaszlo.tawa.core.ui.theme.practiceBandPositionOf
import hu.repassylaszlo.tawa.core.ui.theme.practiceColor

/** Stops around the hue wheel, enough to hide the seams. */
internal const val SPECTRUM_STOPS = 12

internal const val FULL_TURN_DEGREES = 360f
private const val HEX_RGB_MASK = 0x00FFFFFF

/** Test tags of the dialog. */
const val PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG = "practice_color_custom_dialog"
const val PRACTICE_COLOR_CUSTOM_PREVIEW_TEST_TAG = "practice_color_custom_preview"
const val PRACTICE_COLOR_HUE_SLIDER_TEST_TAG = "practice_color_hue_slider"
const val PRACTICE_COLOR_SATURATION_SLIDER_TEST_TAG = "practice_color_saturation_slider"
const val PRACTICE_COLOR_BRIGHTNESS_SLIDER_TEST_TAG = "practice_color_brightness_slider"
const val PRACTICE_COLOR_CUSTOM_CONFIRM_TEST_TAG = "practice_color_custom_confirm"

/** The hue wheel as gradient stops, red at both ends so that a sweep closes without a seam. */
internal fun hueSpectrum(): List<Color> =
    List(SPECTRUM_STOPS + 1) { Color(Hsv(it * FULL_TURN_DEGREES / SPECTRUM_STOPS, 1f, 1f).toArgb()) }

/** The free colour picker: a slider each for hue, saturation and brightness, and a preview dot. */
@Composable
internal fun CustomColorDialog(initialArgb: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val initial = remember(initialArgb) { hsvOf(initialArgb) }
    var hue by rememberSaveable { mutableFloatStateOf(initial.hue) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial.saturation) }
    var bandPosition by rememberSaveable { mutableFloatStateOf(practiceBandPositionOf(initialArgb)) }
    val committed = practiceBandColor(hue, saturation, bandPosition)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(PRACTICE_COLOR_CUSTOM_DIALOG_TEST_TAG),
        title = { Text(stringResource(R.string.practice_editor_color_custom_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CustomColorPreview(argb = committed)
                GradientSlider(
                    label = stringResource(R.string.practice_editor_color_hue),
                    fraction = hue / FULL_TURN_DEGREES,
                    trackColors = remember { hueSpectrum() },
                    testTag = PRACTICE_COLOR_HUE_SLIDER_TEST_TAG,
                    onFractionChange = { hue = it * FULL_TURN_DEGREES },
                )
                GradientSlider(
                    label = stringResource(R.string.practice_editor_color_saturation),
                    fraction = saturation,
                    trackColors = remember(hue, bandPosition) {
                        listOf(
                            Color(practiceBandColor(hue, 0f, bandPosition)),
                            Color(practiceBandColor(hue, 1f, bandPosition)),
                        )
                    },
                    testTag = PRACTICE_COLOR_SATURATION_SLIDER_TEST_TAG,
                    onFractionChange = { saturation = it },
                )
                GradientSlider(
                    label = stringResource(R.string.practice_editor_color_brightness),
                    fraction = bandPosition,
                    trackColors = remember(hue, saturation) {
                        listOf(
                            Color(practiceBandColor(hue, saturation, 0f)),
                            Color(practiceBandColor(hue, saturation, 1f)),
                        )
                    },
                    testTag = PRACTICE_COLOR_BRIGHTNESS_SLIDER_TEST_TAG,
                    onFractionChange = { bandPosition = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(committed) },
                modifier = Modifier.testTag(PRACTICE_COLOR_CUSTOM_CONFIRM_TEST_TAG),
            ) {
                Text(stringResource(R.string.practice_editor_color_custom_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun CustomColorPreview(argb: Int) {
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
                .background(practiceColor(argb)),
        )
        // A hex code, not a translatable phrase: the same six digits in every locale.
        Text(
            text = "#%06X".format(argb and HEX_RGB_MASK),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One axis of the picker; [fraction] is `0f..1f`. */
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
