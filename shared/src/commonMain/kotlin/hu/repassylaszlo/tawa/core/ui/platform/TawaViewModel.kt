package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

/** Makes the app's ViewModels: with Hilt on Android, by hand on Windows. Each app provides its own at the top. */
val LocalViewModelFactory = staticCompositionLocalOf<ViewModelProvider.Factory> {
    error("No LocalViewModelFactory is provided")
}

/** The window's one [VM], made at its first use. */
@Composable
inline fun <reified VM : ViewModel> tawaViewModel(): VM = viewModel(factory = LocalViewModelFactory.current)
