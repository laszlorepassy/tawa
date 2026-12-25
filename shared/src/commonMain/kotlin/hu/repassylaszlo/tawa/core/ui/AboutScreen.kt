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
import hu.repassylaszlo.tawa.core.ui.component.PrimaryPillButton
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.platform.appVersion
import hu.repassylaszlo.tawa.core.ui.platform.rememberTextCopying
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

const val REPOSITORY_URL = "https://github.com/laszlorepassy/tawa"
const val FEEDBACK_URL = "$REPOSITORY_URL/issues/new/choose"

/** Where the default texts of the sittings come from. */
const val OPENING_PRAYER_URL = "https://lamalenateachings.com/drukpa-kargyu-lineage-prayer/"
const val DEDICATION_PRAYER_URL = "https://lamalenateachings.com/sharing-merit/"
const val COOKIE_URL = "https://paypal.me/repassyl"

/** The version, where the source is, where to write about the app, the licences, who made it, and how to thank him. */
@Composable
fun AboutScreen(version: String = appVersion(), builtFrom: String = BUILT_FROM) {
    var showsLicences by rememberSaveable { mutableStateOf(false) }
    if (showsLicences) {
        LicencesScreen(onBack = { showsLicences = false })
        return
    }
    val links = LocalUriHandler.current
    Scaffold(topBar = { MenuTopBar(stringResource(Str.menu_about)) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            VersionFact(versionLine(version, builtFrom), commitUrl(builtFrom))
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
            PrayerSource(stringResource(Str.about_opening_prayer), OPENING_PRAYER_URL)
            PrayerSource(stringResource(Str.about_dedication_prayer), DEDICATION_PRAYER_URL)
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
private fun PrayerSource(title: String, url: String) {
    val links = LocalUriHandler.current
    SettingsNavigationRow(
        title = title,
        subtitle = stringResource(Str.about_prayer_supporting),
        onClick = { links.openUri(url) },
    )
    SettingsRowDivider()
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
