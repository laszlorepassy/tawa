package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.LocalBackHandlers
import hu.repassylaszlo.tawa.core.ui.platform.LocalMessageBar
import hu.repassylaszlo.tawa.core.ui.platform.LocalViewModelFactory
import kotlinx.coroutines.launch

/**
 * What is in a window of the app, the same on every platform with one: the app itself, the Back handlers, the message
 * bar and the ViewModels. [links] opens the addresses; [overlay] is drawn over the app, for what a platform asks for.
 * [owner] keeps the ViewModels; a test passes its own, so it can clear them before it closes the database.
 */
@Composable
fun AppFrame(
    graph: AppGraph,
    handlers: BackHandlers,
    links: UriHandler,
    settings: AppSettings,
    openTimerSignal: Int,
    owner: ViewModelStoreOwner = rememberAppViewModels(),
    overlay: @Composable () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(
        LocalUriHandler provides links,
        LocalViewModelStoreOwner provides owner,
        LocalViewModelFactory provides graph,
        LocalBackHandlers provides handlers,
        LocalMessageBar provides { text -> scope.launch { snackbar.showSnackbar(text) } },
    ) {
        Surface(Modifier.fillMaxSize()) {
            Box {
                TawaApp(settings = settings, openTimerSignal = openTimerSignal)
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            overlay()
        }
    }
}

/** The ViewModels of a window. They live as long as the window: it may be hidden, but it is not closed. */
fun appViewModels(): ViewModelStoreOwner = AppViewModels()

@Composable
fun rememberAppViewModels(): ViewModelStoreOwner = remember { appViewModels() }

private class AppViewModels : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}
