package hu.repassylaszlo.tawa.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.REPOSITORY_URL
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.component.Banner
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource

/** The Download section of the README, and of the Hungarian one: `#letöltés`. */
const val DOWNLOAD_URL = "$REPOSITORY_URL#download"
const val HUNGARIAN_DOWNLOAD_URL = "$REPOSITORY_URL/blob/main/README.hu.md#let%C3%B6lt%C3%A9s"

fun downloadUrl(locale: AppLocale): String =
    if (locale.language == AppLanguage.HUNGARIAN.tag) HUNGARIAN_DOWNLOAD_URL else DOWNLOAD_URL

/** Looks for a new version whenever the app comes to the front; [Updates] sees to it that it does not ask often. */
@Composable
fun LookForUpdates(viewModel: UpdateViewModel) {
    val installed = installedBuild()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.look(installed) }
}

/** Says that there is a newer build than the installed one, until it is closed, and installs it if that can be done. */
@Composable
fun UpdateNotice(viewModel: UpdateViewModel) {
    val check by viewModel.check.collectAsState()
    val installed = installedBuild()
    val offered = check.offer(installed) ?: return
    LaunchedEffect(offered) { viewModel.noteOffered(offered) }
    val step by viewModel.step.collectAsState()
    val message = when {
        step == UpdateStep.WORKING && viewModel.reopens -> Str.update_banner_working
        step == UpdateStep.WORKING -> Str.update_banner_working_closes
        step == UpdateStep.READY -> Str.update_banner_ready
        // Of the installed version too there may be a newer build; only its date would look like a mistake.
        offered.version == installed?.version -> Str.update_banner_same_version
        else -> Str.update_banner
    }
    val action = when (step) {
        UpdateStep.WORKING -> null
        UpdateStep.BY_HAND -> Str.update_banner_action
        UpdateStep.FOUND, UpdateStep.READY -> Str.update_banner_install
    }
    val links = LocalUriHandler.current
    val url = downloadUrl(appLocale())
    Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        Banner(
            message = stringResource(message, offered.version.toString()),
            action = action?.let { stringResource(it) },
            onDismiss = { viewModel.dismiss(offered) }.takeIf { step != UpdateStep.WORKING },
            onAction = { if (step == UpdateStep.BY_HAND) links.openUri(url) else viewModel.install(installed) },
        )
    }
}

/**
 * In the General section of Settings. The app always looks for new versions and installs them, so there is no switch
 * for it; only where the system does not let the app install yet is there a row that asks for that permission.
 */
@Composable
fun UpdatePermissionRow(viewModel: UpdateViewModel = tawaViewModel()) {
    val isAllowed by viewModel.isAllowed.collectAsState()
    if (isAllowed || !viewModel.canInstall) return
    SettingsNavigationRow(
        title = stringResource(Str.settings_update_allow),
        subtitle = stringResource(Str.settings_update_allow_supporting),
        onClick = viewModel::askToAllow,
    )
    SettingsRowDivider()
}
