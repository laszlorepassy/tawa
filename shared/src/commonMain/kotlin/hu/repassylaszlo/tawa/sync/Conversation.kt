package hu.repassylaszlo.tawa.sync

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** How long [Conversation.exchangeOnce] waits for another device, and then for what it says. */
private val PEER_WAIT = 6.seconds
private val ANSWER_WAIT = 15.seconds

/** What is said over one connection by this [device]. [join] is called when another device invites this one. */
@Suppress("LongParameterList")
internal class Conversation(
    private val opened: RelayConnection,
    private val device: String,
    private val tables: SyncTables,
    private val pairings: PairingStore,
    private val status: MutableStateFlow<SyncStatus>,
    private val log: SyncLog,
    private val join: suspend (code: String) -> Unit,
) {
    private var isPeerHere = false
    private var isSettled = false

    /** What this device said last since somebody arrived. */
    private var told: SyncState? = null

    /** What this device and those it heard of have in common. */
    private var agreed: SyncState? = null

    suspend fun follow() {
        while (true) handle(opened.events.receive())
    }

    suspend fun exchangeOnce() {
        receiveWithin(PEER_WAIT) { isPeerHere }
        if (isPeerHere) receiveWithin(ANSWER_WAIT) { isSettled || !isPeerHere }
    }

    private suspend fun receiveWithin(limit: Duration, isDone: () -> Boolean) = withTimeoutOrNull(limit) {
        while (!isDone()) handle(opened.events.receive())
    }

    private suspend fun handle(event: SyncEvent) {
        when (event) {
            SyncEvent.PeerHere -> greet()
            SyncEvent.PeerGone -> {
                isPeerHere = false
                status.value = SyncStatus.WAITING
                log.add(SyncLogKind.PEER_GONE)
            }
            SyncEvent.LocalChange -> if (isPeerHere) tables.read(device).takeIf { it != agreed }?.let { tell(it) }
            is SyncEvent.Received -> {
                val message = opened.understand(event)
                if (message == null) log.add(SyncLogKind.UNREADABLE) else answer(message)
            }
        }
    }

    /** Everyone does this when one arrives, so the new one hears of all and they of it. */
    private suspend fun greet() {
        isPeerHere = true
        told = null
        log.add(SyncLogKind.PEER_HERE)
        if (status.value != SyncStatus.CONNECTED) status.value = SyncStatus.WAITING
        opened.send(SyncMessage.Hello(SYNC_VERSION, tables.read(device).fingerprint()))
    }

    private suspend fun answer(message: SyncMessage) {
        when (message) {
            is SyncMessage.Hello -> hear(message)
            is SyncMessage.State -> if (message.version == SYNC_VERSION) takeOver(message)
            is SyncMessage.Invite -> {
                val isFree = pairings.pairing.first()?.isConfirmed == false
                if (isFree && SyncSecret.parse(message.code) != null) join(message.code)
            }
        }
    }

    private suspend fun hear(hello: SyncMessage.Hello) {
        // It has the secret, so it got the code from here.
        pairings.pairing.first()?.takeIf { !it.isConfirmed }?.let { pairings.save(it.copy(isConfirmed = true)) }
        if (hello.version != SYNC_VERSION) {
            status.value = SyncStatus.OTHER_VERSION
            log.add(SyncLogKind.OTHER_VERSION)
            return
        }
        val state = tables.read(device)
        if (state.fingerprint() == hello.fingerprint) {
            agreed = state
            settled()
        } else if (state != told) {
            tell(state)
        }
    }

    private suspend fun takeOver(message: SyncMessage.State) {
        val theirs = try {
            message.toState()
        } catch (failure: IllegalArgumentException) {
            log.add(SyncLogKind.UNREADABLE, describe(failure))
            return
        }
        val merged = tables.receive(theirs, device)
        // The others heard it too, and come to the same by themselves if they know what this device said.
        if (merged != theirs && merged != told) tell(merged)
        agreed = merged
        settled()
    }

    private suspend fun settled() {
        isSettled = true
        status.value = SyncStatus.CONNECTED
        log.add(SyncLogKind.IN_SYNC)
    }

    private suspend fun tell(state: SyncState) {
        opened.send(SyncMessage.State(SYNC_VERSION, state.values.toList()))
        told = state
        agreed = state
    }
}
