package hu.repassylaszlo.tawa.core.ui.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** What [currentTexts] returns; the desktop app provides it anew when its language changes. */
val LocalTexts = staticCompositionLocalOf<Texts> { ValueTexts.ENGLISH }

@Composable
actual fun currentTexts(): Texts = LocalTexts.current
