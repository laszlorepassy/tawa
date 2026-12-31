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
@Suppress("LongParameterList", "TooManyFunctions") // A function for each step of the exchange.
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

    /** The relay has said who is here, and what it kept, if anything, came before that. */
    var isJoined = false
        private set
    private var isStoring = false

    /** A newer or older app has written what the relay keeps, or is here: it is not written over. */
    var hasOtherVersion = false
        private set

    /** What this device said last since somebody arrived. */
    private var told: SyncState? = null

    /** What this device and those it heard of, or the relay, have in common. */
    var agreed: SyncState? = null
        private set

    /** For a code that is shown: until a device that took it has what is here. */
    suspend fun followUntilPaired() {
        while (!isSettled || pairings.pairing.first()?.isConfirmed != true) handle(opened.events.receive())
        receiveWithin(ANSWER_WAIT) { !isStoring }
    }

    /** Takes what the relay kept, leaves there what is new here, and hears out a device that is there now. */
    suspend fun exchangeOnce() {
        receiveWithin(PEER_WAIT) { isJoined }
        if (isPeerHere) receiveWithin(ANSWER_WAIT) { isSettled || !isPeerHere }
        receiveWithin(ANSWER_WAIT) { !isStoring }
    }

    private suspend fun receiveWithin(limit: Duration, isDone: () -> Boolean) = withTimeoutOrNull(limit) {
        while (!isDone()) handle(opened.events.receive())
    }

    private suspend fun handle(event: SyncEvent) {
        when (event) {
            SyncEvent.PeerHere -> greet()
            SyncEvent.PeerGone -> {
                isPeerHere = false
                isJoined = true
                if (!hasOtherVersion) status.value = SyncStatus.WAITING
                log.add(SyncLogKind.PEER_GONE)
                tellNews()
            }
            // Not before what the relay kept is taken over, or it would be lost under this.
            SyncEvent.LocalChange -> if (isJoined) tellNews()
            SyncEvent.Stored -> {
                isStoring = false
                log.add(SyncLogKind.STORED)
            }
            is SyncEvent.Received -> {
                val message = opened.understand(event)
                if (message == null) log.add(SyncLogKind.UNREADABLE) else answer(message)
            }
        }
    }

    /** Everyone does this when one arrives, so the new one hears of all and they of it. */
    private suspend fun greet() {
        isPeerHere = true
        isJoined = true
        isSettled = false
        told = null
        log.add(SyncLogKind.PEER_HERE)
        if (status.value != SyncStatus.CONNECTED) status.value = SyncStatus.WAITING
        opened.send(SyncMessage.Hello(SYNC_VERSION, tables.read(device).fingerprint()))
        // The relay has nothing yet.
        if (agreed == null) tellNews()
    }

    /**
     * Sends what the others, or the relay, do not have yet. A device whose code nobody has taken says nothing: what it
     * would find at the relay later has to be from another one.
     */
    private suspend fun tellNews() {
        if (hasOtherVersion || pairings.pairing.first()?.isConfirmed != true) return
        val state = tables.read(device)
        if (state != agreed) tell(state)
    }

    private suspend fun answer(message: SyncMessage) {
        when (message) {
            is SyncMessage.Hello -> hear(message)
            is SyncMessage.State ->
                if (message.version in OLDEST_READABLE_VERSION..SYNC_VERSION) takeOver(message) else otherVersion()
            is SyncMessage.Invite -> {
                val isFree = pairings.pairing.first()?.isConfirmed == false
                if (isFree && SyncSecret.parse(message.code) != null) join(message.code)
            }
        }
    }

    /** It has the secret, so it got the code from here. */
    private suspend fun confirm() {
        pairings.pairing.first()?.takeIf { !it.isConfirmed }?.let { pairings.save(it.copy(isConfirmed = true)) }
    }

    private suspend fun otherVersion() {
        hasOtherVersion = true
        status.value = SyncStatus.OTHER_VERSION
        log.add(SyncLogKind.OTHER_VERSION)
    }

    private suspend fun hear(hello: SyncMessage.Hello) {
        confirm()
        if (hello.version != SYNC_VERSION) {
            otherVersion()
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
        confirm()
        val merged = tables.receive(theirs, device)
        // The others heard it too, and come to the same by themselves if they know what this device said.
        // What an older version left there is replaced, but never what a newer one did.
        val isNews = merged != theirs || message.version < SYNC_VERSION
        if (isNews && merged != told && !hasOtherVersion) tell(merged)
        agreed = merged
        settled()
    }

    private suspend fun settled() {
        isSettled = true
        status.value = if (isPeerHere) SyncStatus.CONNECTED else SyncStatus.WAITING
        log.add(SyncLogKind.IN_SYNC)
    }

    private suspend fun tell(state: SyncState) {
        opened.send(SyncMessage.State(SYNC_VERSION, state.values.toList()), isKept = true)
        isStoring = true
        told = state
        agreed = state
    }
}
