package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.appVersion
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

const val REPOSITORY_URL = "https://github.com/laszlorepassy/tawa"
const val FEEDBACK_URL = "$REPOSITORY_URL/issues/new/choose"
const val COOKIE_URL = "https://paypal.me/repassyl"

/** The version, where the source is, where to write about the app, the licences, who made it, and how to thank him. */
@Composable
fun AboutScreen(version: String = appVersion()) {
    var showsLicences by rememberSaveable { mutableStateOf(false) }
    if (showsLicences) {
        LicencesScreen(onBack = { showsLicences = false })
        return
    }
    val links = LocalUriHandler.current
    Scaffold(topBar = { MenuTopBar(stringResource(Str.menu_about)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Fact(stringResource(Str.about_version), version)
            SettingsRowDivider()
            SettingsNavigationRow(
                title = stringResource(Str.about_source),
                subtitle = REPOSITORY_URL.removePrefix("https://"),
                onClick = { links.openUri(REPOSITORY_URL) },
            )
            SettingsRowDivider()
            SettingsNavigationRow(
                title = stringResource(Str.about_feedback),
                subtitle = stringResource(Str.about_feedback_supporting),
                onClick = { links.openUri(FEEDBACK_URL) },
            )
            SettingsRowDivider()
            SettingsNavigationRow(
                title = stringResource(Str.about_licences),
                subtitle = stringResource(Str.about_licences_supporting),
                onClick = { showsLicences = true },
            )
            SettingsRowDivider()
            Fact(stringResource(Str.about_author), stringResource(Str.about_author_name))
            PrimaryPillButton(
                stringResource(Str.about_cookie),
                onClick = { links.openUri(COOKIE_URL) },
                modifier = Modifier.padding(Spacing.lg),
            )
        }
    }
}

@Composable
private fun Fact(name: String, value: String) {
    Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
