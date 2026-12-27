package hu.repassylaszlo.tawa.core.ui.platform

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.domain.AppBuild

/**
 * The web app has no build of its own yet (step 4 gives it one); `null` is what the other apps say when they run from
 * the source, so the update checks treat it the same way.
 */
@Composable
actual fun installedBuild(): AppBuild? = null
