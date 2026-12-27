package hu.repassylaszlo.tawa.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.ThemeChoice

/** The app in the theme the user picked; [systemDark] says whether the system is dark, for [ThemeChoice.SYSTEM]. */
@Composable
fun ChosenTheme(
    theme: ThemeChoice,
    systemDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) = TawaTheme(
    darkTheme = when (theme) {
        ThemeChoice.SYSTEM -> systemDark
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    },
    content = content,
)
