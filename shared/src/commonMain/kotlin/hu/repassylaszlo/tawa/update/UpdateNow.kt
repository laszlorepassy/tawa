package hu.repassylaszlo.tawa.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Looks for a new version at the push of a button, whether or not the app looks by itself, and takes what it found.
 * A run from the source has nothing to compare, so it has no button.
 */
@Composable
fun UpdateNowRow(viewModel: UpdateViewModel) {
    val installed = installedBuild()
    val page = remember { pageUpdate() }
    if (installed == null && page == null) return
    val scope = rememberCoroutineScope()
    var isLooking by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<UpdateFound?>(null) }
    val step by viewModel.step.collectAsState()
    val links = LocalUriHandler.current
    val url = downloadUrl(appLocale())
    Column(
        Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        OutlinedButton(
            enabled = !isLooking,
            onClick = {
                isLooking = true
                found = null
                scope.launch {
                    found = page?.look() ?: viewModel.lookNow(installed)
                    isLooking = false
                }
            },
        ) { Text(stringResource(if (isLooking) Str.update_now_looking else Str.update_now)) }
        val result = found ?: return@Column
        val isWorking = page == null && step == UpdateStep.WORKING
        val message = when {
            isWorking -> Str.update_banner_working
            result == UpdateFound.LATEST -> Str.update_now_latest
            result == UpdateFound.NEWER -> Str.update_now_newer
            else -> Str.update_now_failed
        }
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        if (result == UpdateFound.NEWER && !isWorking) {
            val isByHand = page == null && step == UpdateStep.BY_HAND
            Button(
                onClick = {
                    when {
                        page != null -> page.apply()
                        isByHand -> links.openUri(url)
                        else -> viewModel.install(installed)
                    }
                },
            ) { Text(stringResource(if (isByHand) Str.update_banner_action else Str.update_banner_install)) }
        }
    }
}
