@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.repassylaszlo.tawa.core.ui.platform.PersistHint
import hu.repassylaszlo.tawa.core.ui.platform.PersistNotice
import hu.repassylaszlo.tawa.core.ui.platform.PersistState
import hu.repassylaszlo.tawa.core.ui.platform.persistBrowserOf
import hu.repassylaszlo.tawa.core.ui.platform.persistHintFor
import hu.repassylaszlo.tawa.core.ui.platform.persistNoticeFor
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsBoolean
import kotlin.js.Promise
import kotlin.js.toBoolean
import kotlinx.coroutines.await
import kotlinx.coroutines.launch

/**
 * The local storage key of the permanent-storage offer. It is set once the user has chosen *Later*, *OK*, or was refused:
 * then the offer is not shown at the start again. The browser's own answer is always asked, so the key is not the
 * storage's state.
 */
private const val PERSIST_OFFER_KEY = "tawa.persist-offer-dismissed"

/**
 * Reads what the page knows about its storage: whether the API exists, whether the browser already keeps the data (asked
 * as a question, not as a request), whether the offer was dismissed, and the browser's family. The request itself
 * (`persist()`) is never made at the start; only [requestPersistNow] makes it, from a click.
 */
suspend fun readPersistState(): PersistState = PersistState(
    supported = hasPersistApi(),
    persisted = persistedAnswer().await<JsBoolean>().toBoolean(),
    dismissed = hasStoredItem(PERSIST_OFFER_KEY),
    refused = false,
    browser = persistBrowserOf(userAgent()),
    installed = isInstalled(),
)

/**
 * Asks the browser to keep the data. It must be called straight from a click, so the browser sees the user's gesture;
 * Firefox then asks the user, and the other browsers decide on their own. The caller awaits the answer.
 */
fun requestPersistNow(): Promise<JsBoolean> = js(
    "(navigator.storage && navigator.storage.persist) ? navigator.storage.persist() : Promise.resolve(false)",
)

private fun hasPersistApi(): Boolean = js("!!(navigator.storage && navigator.storage.persist)")

private fun persistedAnswer(): Promise<JsBoolean> = js(
    "(navigator.storage && navigator.storage.persisted) ? navigator.storage.persisted() : Promise.resolve(false)",
)

private fun userAgent(): String = js("navigator.userAgent || ''")

private fun hasStoredItem(key: String): Boolean = js("localStorage.getItem(key) !== null")

private fun storeItem(key: String, value: String): Unit = js("localStorage.setItem(key, value)")

private fun storeOfferDismissed() = storeItem(PERSIST_OFFER_KEY, "1")

/**
 * The notice over the app: the offer of permanent storage (its button asks the browser), the refusal of this visit, or
 * the advice for a browser that cannot be asked. Nothing is shown once the storage is kept, or once the offer was
 * dismissed (and then stored, so the next start does not show it).
 */
@Composable
fun PersistentStorageNotice() {
    var state by remember { mutableStateOf<PersistState?>(null) }
    LaunchedEffect(Unit) { state = readPersistState() }
    val current = state ?: return
    val scope = rememberCoroutineScope()
    when (val notice = persistNoticeFor(current)) {
        PersistNotice.Hidden -> Unit
        is PersistNotice.Ask -> {
            val hint = hintSentence(notice.hint)
            Notice(
                text = joined(stringResource(Str.web_persist_text), hint),
                action = stringResource(Str.web_persist_later),
                onAction = {
                    storeOfferDismissed()
                    state = current.copy(dismissed = true)
                },
                extra = {
                    TextButton(onClick = {
                        // The request goes out at once, from the click; only its answer is waited for.
                        val answer = requestPersistNow()
                        scope.launch { state = answeredState(current, answer.await<JsBoolean>().toBoolean()) }
                    }) { Text(stringResource(Str.web_persist_allow)) }
                },
            )
        }
        is PersistNotice.Refused -> {
            val hint = hintSentence(notice.hint)
            Notice(
                text = joined(stringResource(Str.web_persist_refused), hint),
                action = stringResource(Str.web_backup_dismiss),
                onAction = { state = current.copy(refused = false) },
            )
        }
        PersistNotice.Unsupported -> Notice(
            text = stringResource(Str.web_persist_unsupported),
            action = stringResource(Str.web_backup_dismiss),
            onAction = {
                storeOfferDismissed()
                state = current.copy(dismissed = true)
            },
        )
    }
}

/**
 * The storage status in the settings, with the request again, from the click. A page that is not kept can ask once more,
 * and the answer is shown there.
 */
@Composable
fun PersistentStorageRow() {
    var state by remember { mutableStateOf<PersistState?>(null) }
    LaunchedEffect(Unit) { state = readPersistState() }
    val current = state ?: return
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(Str.web_persist_title))
        if (!current.supported) {
            Text(stringResource(Str.web_persist_unsupported))
        } else {
            val status = if (current.persisted) Str.web_persist_on else Str.web_persist_off
            val hint = hintSentence(persistHintFor(current.browser, current.installed))
            Text(joined(stringResource(status), hint))
        }
        if (current.supported && !current.persisted) {
            TextButton(onClick = {
                val answer = requestPersistNow()
                scope.launch { state = answeredState(current, answer.await<JsBoolean>().toBoolean()) }
            }) { Text(stringResource(Str.web_persist_allow)) }
        }
    }
}

/**
 * The state after a request. Granted: kept. Refused: stored as dismissed, so the next start does not show the offer, and
 * shown as refused in this visit.
 */
private fun answeredState(current: PersistState, granted: Boolean): PersistState {
    if (granted) return current.copy(persisted = true, refused = false)
    storeOfferDismissed()
    return current.copy(refused = true, dismissed = true)
}

/** The browser's advice sentence, or empty when the browser has none. */
@Composable
private fun hintSentence(hint: PersistHint): String = when (hint) {
    PersistHint.FIREFOX_PROMPT -> stringResource(Str.web_persist_hint_firefox)
    PersistHint.CHROMIUM_AUTOMATIC -> stringResource(Str.web_persist_hint_chromium)
    PersistHint.IOS_ADD_TO_HOME_SCREEN -> stringResource(Str.web_persist_hint_ios)
    PersistHint.NONE -> ""
}

private fun joined(text: String, hint: String): String = if (hint.isEmpty()) text else "$text $hint"
