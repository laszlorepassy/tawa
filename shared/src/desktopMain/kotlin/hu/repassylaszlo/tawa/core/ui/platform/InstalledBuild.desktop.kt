package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.buildOf

@Composable
actual fun installedBuild(): AppBuild? = runningBuild()

/** The packed app gets these from its launcher. */
fun runningBuild(): AppBuild? = buildOf(
    version = System.getProperty("jpackage.app-version").orEmpty(),
    time = System.getProperty("tawa.build-time").orEmpty(),
)
