@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.component.SettingsNavigationRow
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsString
import kotlin.js.Promise
import kotlinx.coroutines.await

/** What the browser lets the page offer for its installation: the card over the app and the settings row follow it. */
enum class InstallWay {
    /** The browser's own install dialog, which the button opens (Chrome, Edge). Only from a click, once per event. */
    DIALOG,

    /** The steps on an iPhone, an iPod or an iPad: Share, then Add to Home Screen. */
    IOS_STEPS,

    /** The steps in Safari on a Mac: File, then Add to Dock. */
    MAC_STEPS,

    /** The browser's menu: a Chromium browser that has no dialog to offer at the moment. */
    MENU,

    /** Nothing to offer: the page is installed already, or the browser cannot install it (Firefox on a computer). */
    NONE,
}

/**
 * The installation of the web app, as the browser allows it here. [way] is read again when the browser says that its
 * install dialog came or went, and when the app was installed (see [WatchInstall]).
 */
object BrowserInstall {
    var way by mutableStateOf(installWay())
        private set

    /** Reads the browser again. */
    fun refresh() {
        way = installWay()
    }

    /**
     * Opens the browser's install dialog. It has to be called straight from a click, or the browser shows nothing. The
     * browser's event is used up by the dialog, so afterwards the page is offered through the browser's menu only.
     */
    fun install() {
        refresh()
        if (way != InstallWay.DIALOG) return
        runInstallPrompt().then { answer ->
            refresh()
            answer
        }
    }
}

/**
 * Keeps [BrowserInstall.way] up to date while the page is open: the browser says when its install dialog comes or goes,
 * and when the app was installed (index.html sends these).
 */
@Composable
fun WatchInstall() {
    LaunchedEffect(Unit) {
        while (true) {
            BrowserInstall.refresh()
            installChanged().await<JsAny?>()
        }
    }
}

/**
 * The card over the app, while the page can be installed and the user has not said no to it: an Install button when
 * the browser opens its dialog, otherwise the steps for the browser in use. [onLater] hides it for good.
 */
@Composable
internal fun InstallNotice(way: InstallWay, onLater: () -> Unit) {
    Surface(tonalElevation = 3.dp, shape = MaterialTheme.shapes.medium) {
        // As the other notices: the buttons are under the text, where a phone has the room for them.
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                stringResource(Str.web_install_title),
                Modifier.padding(end = 12.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(Str.web_install_pitch), Modifier.padding(end = 12.dp))
            if (way != InstallWay.DIALOG) {
                Text(installSteps(way), Modifier.padding(top = 8.dp, end = 12.dp))
            }
            FlowRow(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text(stringResource(Str.web_install_dismiss)) }
                if (way == InstallWay.DIALOG) {
                    TextButton(onClick = BrowserInstall::install) { Text(stringResource(Str.web_install_button)) }
                }
            }
        }
    }
}

/**
 * The row of the settings, while the page can be installed. Where the browser opens its dialog, the row installs at
 * once; elsewhere it shows the steps in a dialog. Nothing is shown where there is nothing to offer.
 */
@Composable
internal fun InstallRow() {
    LaunchedEffect(Unit) { BrowserInstall.refresh() }
    var stepsOpen by remember { mutableStateOf(false) }
    val way = BrowserInstall.way
    if (way != InstallWay.NONE) {
        SettingsNavigationRow(
            title = stringResource(Str.web_install_row_title),
            subtitle = stringResource(
                when (way) {
                    InstallWay.DIALOG -> Str.web_install_row_prompt
                    InstallWay.IOS_STEPS, InstallWay.MAC_STEPS -> Str.web_install_row_steps
                    else -> Str.web_install_row_menu
                },
            ),
            onClick = {
                if (way == InstallWay.DIALOG) {
                    BrowserInstall.install()
                } else {
                    stepsOpen = true
                }
            },
            icon = TawaIcons.Export,
        )
        SettingsRowDivider()
    }
    if (stepsOpen) {
        AlertDialog(
            onDismissRequest = { stepsOpen = false },
            text = { Text(installSteps(way)) },
            confirmButton = {
                TextButton(onClick = { stepsOpen = false }) { Text(stringResource(Str.action_ok)) }
            },
        )
    }
}

/** The steps of the browser in use, for the card and for the dialog of the settings row. */
@Composable
private fun installSteps(way: InstallWay): String = stringResource(
    when (way) {
        InstallWay.IOS_STEPS -> Str.web_install_text
        InstallWay.MAC_STEPS -> Str.web_install_mac_text
        else -> Str.web_install_menu_text
    },
)

/** Which installation the browser allows the page, in the order that decides which one is offered. */
private fun installWay(): InstallWay = when {
    isInstalled() || appInstalledHere() -> InstallWay.NONE
    isIosDevice() -> InstallWay.IOS_STEPS
    dialogReady() -> InstallWay.DIALOG
    isMacSafari() -> InstallWay.MAC_STEPS
    isChromium() -> InstallWay.MENU
    else -> InstallWay.NONE
}

/**
 * Whether the browser is on an iPhone, an iPod or an iPad (any browser there). An iPad may say that it is a Mac, and
 * then its touch points tell it apart.
 */
private fun isIosDevice(): Boolean = js(
    """/iPhone|iPod|iPad/.test(navigator.userAgent)
        || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)""",
)

/** Safari on a Mac, not one of the other browsers that say they are Safari there. */
private fun isMacSafari(): Boolean = js(
    """/Macintosh/.test(navigator.userAgent) && /Safari/.test(navigator.userAgent)
        && !/Chrome|Chromium|Edg|OPR|Firefox|FxiOS|CriOS/.test(navigator.userAgent)
        && navigator.maxTouchPoints <= 1""",
)

/** Chrome, Edge and the other browsers built on Chromium, which have an install entry in their menu. */
private fun isChromium(): Boolean = js("/Chrome|Chromium|Edg/.test(navigator.userAgent)")

/** Whether the app was installed from this page: index.html notes the event. */
private fun appInstalledHere(): Boolean = js("window.tawaAppInstalled === true")

/** Whether the browser's install dialog can be opened now: index.html keeps its event until it is used. */
private fun dialogReady(): Boolean = js("window.tawaInstallPrompt != null")

/** Opens the browser's install dialog (see index.html). Its answer is 'accepted', 'dismissed' or 'unavailable'. */
private fun runInstallPrompt(): Promise<JsString> = js("window.tawaRunInstall()")

/** Resolves at the next change of the install offer, so that the page reads it again. */
private fun installChanged(): Promise<JsAny?> = js(
    """new Promise((resolve) => window.addEventListener(
        'tawa-install-change', () => resolve(null), { once: true }))""",
)
