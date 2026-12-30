package hu.repassylaszlo.tawa.sync

import kotlin.concurrent.Volatile
import hu.repassylaszlo.tawa.core.data.AppDatabase
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** One tap writes several times, and counting mantras writes with each of them. */
private val CHANGE_PAUSE = 1.seconds
private val QUIET_TIME = 2.seconds

/** Everything is sent each time, and counting slowly leaves a quiet moment after every bead. */
private val SEND_GAP = 10.seconds

/**
 * While no other device is connected, only the relay takes what is sent, and every time it stores it: that waits, to
 * spare the relay. What is waiting when the connection is closed goes then.
 */
private val SEND_GAP_ALONE = 5.minutes
private val FLUSH_LIMIT = 5.seconds
private val FIRST_RETRY = 5.seconds
private val LAST_RETRY = 5.minutes

private val ONCE_LIMIT = 25.seconds

enum class SyncStatus {
    /** The relay cannot be reached. */
    OFFLINE,

    /** No other device is connected; the relay keeps the records for them. */
    WAITING,
    CONNECTED,

    /** The app on another device is too old for this one, or the other way round. */
    OTHER_VERSION,
}

enum class JoinResult { JOINED, NOT_A_CODE, NO_ANSWER }

/**
 * Keeps the records of any number of devices the same. The relay passes the messages of those that are connected on to
 * each other, and keeps the last state sent, encrypted, for those that connect later.
 */
class Sync(
    private val relay: Relay,
    private val pairings: PairingStore,
    private val tables: SyncTables,
    private val database: AppDatabase,
    val log: SyncLog,
) {
    private val mutableStatus = MutableStateFlow(SyncStatus.OFFLINE)
    val status: StateFlow<SyncStatus> = mutableStatus.asStateFlow()

    /** `false` in a build without a relay. */
    val isAvailable: Boolean get() = relay.isSet
    val pairing: Flow<Pairing?> get() = pairings.pairing

    /** A second connection of the same device would push the first one out of the room. */
    private val connecting = Mutex()

    @Volatile
    private var connection: RelayConnection? = null

    /**
     * Stays connected for as long as it runs and the device has a code. When it is cancelled, as the browser does when
     * the page is hidden, the connection is closed and the status is offline.
     */
    @Suppress("InjectDispatcher") // Merging and encrypting years of records takes a while.
    suspend fun run() = withContext(Dispatchers.Default) {
        if (!isAvailable) return@withContext
        try {
            pairings.pairing.map { it?.copy(isConfirmed = true) }.distinctUntilChanged().collectLatest { pairing ->
                pairing?.let { stayConnected(it) }
            }
        } finally {
            mutableStatus.value = SyncStatus.OFFLINE
        }
    }

    /** One quick exchange, with the relay and with a device that is there. */
    suspend fun once() {
        val pairing = pairings.pairing.first()?.takeIf { isAvailable && it.isConfirmed }
        // When run() is connected, it sends the changes too.
        if (pairing == null || !connecting.tryLock()) return
        try {
            tables.read(pairing.device)
            withTimeoutOrNull(ONCE_LIMIT) { attempt { connect(pairing) { it.exchangeOnce() } } }
        } finally {
            connecting.unlock()
        }
    }

    /** Makes a code for the first other device to join with. */
    suspend fun offer() = start(Pairing(SyncSecret.random().code, isConfirmed = false))

    /** Takes back an [offer] nobody took. */
    suspend fun withdraw() = pairings.dropUnconfirmed()

    /**
     * Joins the device that shows [code]. One that is already in sync with others stays with them, and brings the
     * other device in instead.
     */
    suspend fun accept(code: String): JoinResult {
        val secret = SyncSecret.parse(code)
        val current = pairings.pairing.first()?.takeIf { it.isConfirmed }
        return when {
            secret == null -> JoinResult.NOT_A_CODE
            current?.code == secret.code -> JoinResult.JOINED
            current == null -> JoinResult.JOINED.also { start(Pairing(secret.code, isConfirmed = true)) }
            relay.invite(secret, current.code, log) -> JoinResult.JOINED
            else -> JoinResult.NO_ANSWER
        }
    }

    /** Takes this device out. It keeps what it has, and the others stay in sync with each other. */
    suspend fun unpair() = pairings.clear()

    private suspend fun start(pairing: Pairing) {
        tables.forget()
        pairings.save(pairing)
    }

    private suspend fun stayConnected(pairing: Pairing) = connecting.withLock {
        coroutineScope {
            launch {
                tables.watch(database, pairing.device, { gap(status) }) {
                    connection?.events?.trySend(SyncEvent.LocalChange)
                }
            }
            var pause = FIRST_RETRY
            while (true) {
                if (attempt { connect(pairing) { it.follow() } }) pause = FIRST_RETRY
                // At once: during the pause no other device is being looked for.
                mutableStatus.value = SyncStatus.OFFLINE
                delay(pause)
                pause = minOf(pause * 2, LAST_RETRY)
            }
        }
    }

    /** Whether [connect] got as far as the relay before the connection broke. */
    @Suppress("TooGenericExceptionCaught") // Whatever goes wrong has to get into the log.
    private suspend fun attempt(connect: suspend () -> Unit): Boolean {
        try {
            connect()
        } catch (failure: RelayFailure) {
            // No network: the next attempt may succeed.
            log.add(failure)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            log.add(SyncLogKind.FAILED, describe(failure))
            // As if the relay had not been reached, so the pause grows and this does not repeat every few seconds.
            return false
        }
        return mutableStatus.value != SyncStatus.OFFLINE
    }

    private suspend fun connect(pairing: Pairing, talk: suspend (Conversation) -> Unit) {
        val secret = SyncSecret.parse(pairing.code) ?: return
        relay.connect(secret, pairing.device) { opened ->
            connection = opened
            try {
                log.add(SyncLogKind.SERVER_REACHED)
                val conversation = Conversation(opened, pairing.device, tables, pairings, mutableStatus, log) { code ->
                    start(Pairing(code, isConfirmed = true))
                }
                try {
                    talk(conversation)
                } catch (cancelled: CancellationException) {
                    // What is still waiting goes as the app goes away or the page is hidden, but not to the room of a
                    // code that has been left.
                    withContext(NonCancellable) {
                        if (pairings.pairing.first()?.code == pairing.code) {
                            attempt { withTimeoutOrNull(FLUSH_LIMIT) { conversation.tellWaiting() } }
                        }
                    }
                    throw cancelled
                }
            } finally {
                connection = null
            }
        }
    }
}

/** Waits after something was sent. A device that connects meanwhile gets the next change soon. */
private suspend fun gap(status: Flow<SyncStatus>) {
    delay(SEND_GAP)
    withTimeoutOrNull(SEND_GAP_ALONE - SEND_GAP) { status.first { it == SyncStatus.CONNECTED } }
}

/**
 * Calls [onQuiet] when something was written, and then nothing more for a moment; and not again before [gap] is over.
 */
private suspend fun SyncTables.watch(
    database: AppDatabase,
    device: String,
    gap: suspend () -> Unit,
    onQuiet: () -> Unit,
) = coroutineScope {
    val tables = database.invalidationTracker.createFlow("practices", "reminder_slots", "entries")
    val changes = merge(tables.map { }, prayers.map { })
    launch {
        // Without a connection too: the journal has to know what happened when.
        changes.conflate().collect {
            delay(CHANGE_PAUSE)
            read(device)
        }
    }
    val quiet = Channel<Unit>(Channel.CONFLATED)
    launch {
        while (true) {
            quiet.receive()
            onQuiet()
            gap()
        }
    }
    changes.collectLatest {
        delay(QUIET_TIME)
        quiet.send(Unit)
    }
}
