package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import hu.repassylaszlo.tawa.core.ui.component.MenuTopBar
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.appVersion
import hu.repassylaszlo.tawa.core.ui.platform.rememberTextCopying
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

const val REPOSITORY_URL = "https://github.com/laszlorepassy/tawa"
const val FEEDBACK_URL = "$REPOSITORY_URL/issues/new/choose"

/** Where the default opening prayer comes from; the dedication is on the same site. */
const val PRAYER_URL = "https://lamalenateachings.com/drukpa-kargyu-lineage-prayer/"
const val COOKIE_URL = "https://paypal.me/repassyl"

const val WEBSITE_URL_HUNGARIAN = "https://repassylaszlo.hu/tawa/"
const val WEBSITE_URL_ENGLISH = "https://repassylaszlo.hu/en/tawa/"

/** The website in the language the app is shown in; English on any other language, as the texts are. */
fun websiteUrl(locale: AppLocale): String =
    if (locale.language == AppLanguage.HUNGARIAN.tag) WEBSITE_URL_HUNGARIAN else WEBSITE_URL_ENGLISH

/** The version, where the source is, where to write about the app, the licences and who made it. */
@Composable
fun AboutScreen(
    version: String = appVersion(),
    builtFrom: String = BUILT_FROM,
    updateNow: @Composable () -> Unit = {},
) {
    var showsLicences by rememberSaveable { mutableStateOf(false) }
    if (showsLicences) {
        LicencesScreen(onBack = { showsLicences = false })
        return
    }
    val links = LocalUriHandler.current
    val website = websiteUrl(appLocale())
    Scaffold(topBar = { MenuTopBar(stringResource(Str.menu_about)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            VersionFact(versionLine(version, builtFrom), commitUrl(builtFrom))
            updateNow()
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
            SettingsNavigationRow(
                title = stringResource(Str.about_prayers),
                onClick = { links.openUri(PRAYER_URL) },
            )
            SettingsRowDivider()
            SettingsNavigationRow(
                title = stringResource(Str.about_website),
                subtitle = website.removePrefix("https://"),
                onClick = { links.openUri(website) },
            )
            SettingsRowDivider()
            Fact(stringResource(Str.about_author), stringResource(Str.about_author_name))
        }
    }
}

/** A tap opens the commit on GitHub, a long press or a right click copies the line. */
@Composable
private fun VersionFact(line: String, commitUrl: String?) {
    val links = LocalUriHandler.current
    val copy = rememberTextCopying(stringResource(Str.about_version_copied))
    val modifier = if (commitUrl == null) {
        Modifier
    } else {
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = stringResource(Str.about_version_open),
                onLongClickLabel = stringResource(Str.about_version_copy),
                onLongClick = { copy(line) },
                onClick = { links.openUri(commitUrl) },
            )
            .onRightClick { copy(line) }
    }
    Column(modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
        Text(
            stringResource(Str.about_version),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            line,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Modifier.onRightClick(action: () -> Unit): Modifier {
    val latest by rememberUpdatedState(action)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) latest()
            }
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
