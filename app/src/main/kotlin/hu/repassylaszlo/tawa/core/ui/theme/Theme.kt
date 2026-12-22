package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Material 3 in the app's green, light or dark as the phone is set. `window_background` in `res/values` and
 * `res/values-night` repeats the two backgrounds for the frame before Compose draws.
 */
@Composable
fun TawaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}
