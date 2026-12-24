package hu.repassylaszlo.tawa.core.ui.platform

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.buildOf

@Composable
actual fun installedBuild(): AppBuild? {
    val context = LocalContext.current
    return remember(context) { context.installedBuild() }
}

/** The manifest has the build time. */
fun Context.installedBuild(): AppBuild? {
    val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    val metaData = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData
    return buildOf(version, metaData?.getString("hu.repassylaszlo.tawa.BUILD_TIME").orEmpty())
}
