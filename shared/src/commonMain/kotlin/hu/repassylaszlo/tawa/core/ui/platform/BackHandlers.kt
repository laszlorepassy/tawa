package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** The [BackHandler]s on screen; the window sends Esc to [back]. For the main thread. */
class BackHandlers {
    private val handlers = mutableListOf<() -> Unit>()

    fun add(handler: () -> Unit) {
        handlers += handler
    }

    fun remove(handler: () -> Unit) {
        handlers -= handler
    }

    /** `false` when nothing on screen takes it. */
    fun back(): Boolean = handlers.lastOrNull()?.invoke() != null
}

/** The [BackHandlers] of the window; the platform's [BackHandler] adds to them. */
val LocalBackHandlers = staticCompositionLocalOf { BackHandlers() }

/** Shows a message in the app's window; the window provides it. */
val LocalMessageBar = staticCompositionLocalOf<(String) -> Unit> { {} }
