package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.domain.AppBuild

/** The build of the installed app, to compare with the released ones; `null` when it runs from the source. */
@Composable
expect fun installedBuild(): AppBuild?
