@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hu.repassylaszlo.tawa.core.ui.component.SettingsRowDivider
import hu.repassylaszlo.tawa.core.ui.component.SettingsSwitchRow
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.scheduling.pushTimes
import hu.repassylaszlo.tawa.sync.RELAY_URL
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsBoolean
import kotlin.js.JsString
import kotlin.js.Promise
import kotlin.time.Instant

/** How many days of reminders the relay is given: after so long without opening the app, they stop. */
const val PUSH_DAYS = 14

/**
 * The reminders while the app is closed (Web Push), off until turned on in the settings. The relay is told only the
 * times; the names stay in the browser, where the service worker (site/sw.js) reads them when a push comes.
 */
object WebPush {
    /** The relay's key, `null` until it is known, or when the relay or the browser has no push. */
    private var key by mutableStateOf<String?>(null)

    var isOn by mutableStateOf(loadPushId() != null)
        private set

    val isOffered: Boolean get() = isOn || key != null

    /** The plan last handed over, so that an unchanged one is not looked at again. */
    private var sent: String? = null

    private val address: String = RELAY_URL.replaceFirst("ws", "http")

    fun findKey() {
        if (address.isBlank() || key != null) return
        fetchKey(address).then { found ->
            key = found.toString().ifEmpty { null }
            found
        }
    }

    /** Called from the click on the switch: the browser asks for the notifications only then. */
    fun turnOn() {
        val serverKey = key ?: return
        subscribe(serverKey).then { done ->
            if (done.toBoolean()) {
                isOn = true
                sent = null
                BrowserNotifications.refresh()
            }
            done
        }
    }

    fun turnOff() {
        unsubscribe(address)
        isOn = false
        sent = null
    }

    /**
     * Called again and again while the page is open; [plan] is what site/sw.js reads, [times] are those of its
     * reminders. The relay is only asked when the times changed (see [send]).
     */
    fun update(plan: String, times: List<Instant>) {
        if (!isOn || plan == sent) return
        sent = plan
        send(address, plan, pushTimes(times).joinToString(",") { it.toEpochMilliseconds().toString() }).then { done ->
            // Without a network it is tried again at the next round.
            if (!done.toBoolean()) sent = null
            done
        }
    }
}

/** The key of this browser's subscription at the relay, `null` while it is off. Whoever knows it can change the times. */
private fun loadPushId(): String? = storedText("tawa.push")

/** The relay's public key, empty where there is no push: then, or in this browser. */
private fun fetchKey(address: String): Promise<JsString> = js(
    """(('PushManager' in window) && ('serviceWorker' in navigator)
        ? fetch(address + '/push/key').then((r) => r.ok ? r.text() : '').catch(() => '')
        : Promise.resolve(''))""",
)

private fun subscribe(serverKey: String): Promise<JsBoolean> = js(
    """(async () => {
        try {
            if (await Notification.requestPermission() !== 'granted') return false;
            const registration = await navigator.serviceWorker.ready;
            const old = await registration.pushManager.getSubscription();
            if (old) await old.unsubscribe();
            await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: serverKey });
            const bytes = crypto.getRandomValues(new Uint8Array(32));
            localStorage.removeItem('tawa.push.sent');
            localStorage.setItem('tawa.push', Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join(''));
            return true;
        } catch (e) { console.log('Push: ' + e); return false; }
    })()""",
)

private fun unsubscribe(address: String): Unit = js(
    """void (async () => {
        const id = localStorage.getItem('tawa.push');
        localStorage.removeItem('tawa.push');
        localStorage.removeItem('tawa.push.sent');
        await caches.delete('push-tawa');
        const registration = await navigator.serviceWorker.getRegistration();
        const subscription = registration && await registration.pushManager.getSubscription();
        if (!subscription) return;
        const body = JSON.stringify({ endpoint: subscription.endpoint, times: [] });
        await subscription.unsubscribe();
        if (id) await fetch(address + '/push/' + id, { method: 'POST', body });
    })().catch((e) => console.log('Push: ' + e))""",
)

/**
 * Leaves the plan where the service worker finds it, and gives the [times] (comma separated) to the relay, only if it
 * has to know: a time was added or taken away, or the days given are two days short. Times that have passed are no
 * change.
 */
private fun send(address: String, plan: String, times: String): Promise<JsBoolean> = js(
    """(async () => {
        try {
            const id = localStorage.getItem('tawa.push');
            const registration = await navigator.serviceWorker.ready;
            const subscription = await registration.pushManager.getSubscription();
            if (!id || !subscription) return false;
            const cache = await caches.open('push-tawa');
            await cache.put('plan', new Response(plan));
            const wanted = times ? times.split(',').map(Number) : [];
            const before = JSON.parse(localStorage.getItem('tawa.push.sent') || 'null');
            if (before && before.endpoint === subscription.endpoint) {
                const open = before.times.filter((t) => t > Date.now());
                const last = before.times.length ? before.times[before.times.length - 1] : 0;
                const same = open.every((t) => wanted.includes(t))
                    && wanted.every((t) => open.includes(t) || (last && t > last))
                    && (!wanted.length || wanted[wanted.length - 1] - last < 2 * 86400000);
                if (same) return true;
            }
            const body = JSON.stringify({ endpoint: subscription.endpoint, times: wanted });
            // Sent as plain text, so the browser does not ask the relay for permission first.
            const answer = await fetch(address + '/push/' + id, { method: 'POST', body });
            if (answer.ok) localStorage.setItem('tawa.push.sent', JSON.stringify({ endpoint: subscription.endpoint, times: wanted }));
            return answer.ok;
        } catch (e) { console.log('Push: ' + e); return false; }
    })()""",
)

/** The switch in the settings; nothing where there is no push. */
@Composable
internal fun PushRow() {
    LaunchedEffect(Unit) { WebPush.findKey() }
    if (!WebPush.isOffered) return
    SettingsSwitchRow(
        title = stringResource(Str.web_push_title),
        subtitle = stringResource(Str.web_push_text),
        checked = WebPush.isOn,
        onCheckedChange = { if (it) WebPush.turnOn() else WebPush.turnOff() },
        icon = TawaIcons.Gong,
    )
    SettingsRowDivider()
}
