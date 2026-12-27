package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.notYetOnWeb
import hu.repassylaszlo.tawa.domain.AppBuild

@Composable
actual fun installedBuild(): AppBuild? = notYetOnWeb("installedBuild")
