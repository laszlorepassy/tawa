package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Material 3 in the app's green, light or dark as the device is set, unless [darkTheme] says otherwise. On Android
 * `window_background` in `res/values` and `res/values-night` repeats the two backgrounds for the frame before Compose
 * draws.
 */
@Composable
fun TawaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
