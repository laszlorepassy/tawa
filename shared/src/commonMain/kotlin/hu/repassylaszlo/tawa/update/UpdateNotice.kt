package hu.repassylaszlo.tawa.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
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
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import java.util.Locale

/** The Download section of the README, and of the Hungarian one: `#letöltés`. */
const val DOWNLOAD_URL = "$REPOSITORY_URL#download"
const val HUNGARIAN_DOWNLOAD_URL = "$REPOSITORY_URL/blob/main/README.hu.md#let%C3%B6lt%C3%A9s"

fun downloadUrl(locale: Locale): String =
    if (locale.language == AppLanguage.HUNGARIAN.tag) HUNGARIAN_DOWNLOAD_URL else DOWNLOAD_URL

/** Looks for a new version whenever the app comes to the front; [Updates] sees to it that it does not ask often. */
@Composable
fun LookForUpdates(viewModel: UpdateViewModel) {
    val installed = installedBuild()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.look(installed) }
}

/** Says that there is a newer build than the installed one, until it is closed. */
@Composable
fun UpdateNotice(viewModel: UpdateViewModel) {
    val check by viewModel.check.collectAsState()
    val installed = installedBuild()
    val offered = check.offer(installed) ?: return
    // Of the installed version too there may be a newer build; only its date would look like a mistake.
    val message = if (offered.version == installed?.version) Str.update_banner_same_version else Str.update_banner
    val links = LocalUriHandler.current
    val url = downloadUrl(appLocale())
    Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        Banner(
            message = stringResource(message, offered.version.toString()),
            action = stringResource(Str.update_banner_action),
            onDismiss = { viewModel.dismiss(offered) },
            onAction = { links.openUri(url) },
        )
    }
}

/** The switch in the General section of Settings. */
@Composable
fun UpdateCheckRow(viewModel: UpdateViewModel = tawaViewModel()) {
    val check by viewModel.check.collectAsState()
    UpdateCheckRow(check.isOn, viewModel::setOn)
}

@Composable
fun UpdateCheckRow(isOn: Boolean, onSwitch: (Boolean) -> Unit) {
    SettingsSwitchRow(
        title = stringResource(Str.settings_update_check),
        subtitle = stringResource(Str.settings_update_check_supporting),
        checked = isOn,
        onCheckedChange = onSwitch,
    )
    SettingsRowDivider()
}
