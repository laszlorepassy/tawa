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

/** Everything is sent each time, so two changes made one after the other do not go at once. */
private val SEND_GAP = 10.seconds

/** How often the relay is asked what the other devices left there. */
private val CHECK_EVERY = 10.minutes

/** After a failed exchange the next one comes sooner, the first times: the network may be just coming up. */
private val RETRY_AFTER = listOf(30.seconds, 2.minutes)
private val FLUSH_LIMIT = 5.seconds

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

private enum class Exchange { DONE, FAILED, OTHER_VERSION }

/**
 * Keeps the records of any number of devices the same. The relay keeps the last state sent, encrypted: a device leaves
 * there what is new here, and now and then takes what the others left. Only while a code waits for its first device does
 * the connection stay open.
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

    /** Shorter in the tests. */
    var checkEvery = CHECK_EVERY

    /** Shorter in the tests. */
    var retryAfter = RETRY_AFTER

    /** What this device and the relay had in common at the last exchange. */
    @Volatile
    private var synced: SyncState? = null

    /**
     * Syncs for as long as it runs and the device has a code: at once, soon after a change, and otherwise every
     * [checkEvery]. When it is cancelled, as the browser does when the page is hidden, what waits is sent and the status
     * is offline.
     */
    @Suppress("InjectDispatcher") // Merging and encrypting years of records takes a while.
    suspend fun run() = withContext(Dispatchers.Default) {
        if (!isAvailable) return@withContext
        try {
            pairings.pairing.map { it?.copy(isConfirmed = true) }.distinctUntilChanged().collectLatest { pairing ->
                pairing?.let { keepInSync(it) }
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
            guarded { tables.read(pairing.device) }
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

    private suspend fun keepInSync(pairing: Pairing) = coroutineScope {
        val changes = Channel<Unit>(Channel.CONFLATED)
        launch {
            tables.watch(database, onWrite = { guarded { tables.read(pairing.device) } }) {
                changes.trySend(Unit)
                connection?.events?.trySend(SyncEvent.LocalChange)
            }
        }
        synced = null
        try {
            if (pairings.pairing.first()?.isConfirmed == false) awaitFirstDevice(pairing)
            var failures = 0
            while (true) {
                val result = exchange(pairing)
                if (result != Exchange.FAILED) failures = 0
                when (result) {
                    Exchange.DONE -> {
                        delay(SEND_GAP)
                        withTimeoutOrNull(checkEvery - SEND_GAP) {
                            // A database that cannot be read ends the wait too: the exchange tries it again.
                            do changes.receive() while (guarded { tables.read(pairing.device) == synced } == true)
                        }
                    }
                    // Changes do not hurry these: there is nobody to take them.
                    Exchange.FAILED -> delay(retryAfter.getOrNull(failures++) ?: checkEvery)
                    Exchange.OTHER_VERSION -> delay(checkEvery)
                }
            }
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { flush(pairing) }
            throw cancelled
        }
    }

    /** Stays connected until a device has taken the code and has what is here. */
    private suspend fun awaitFirstDevice(pairing: Pairing) {
        while (pairings.pairing.first()?.isConfirmed == false) {
            connecting.withLock { attempt { connect(pairing) { it.followUntilPaired() } } }
            if (pairings.pairing.first()?.isConfirmed == false) {
                mutableStatus.value = SyncStatus.OFFLINE
                delay(checkEvery)
            }
        }
    }

    private suspend fun exchange(pairing: Pairing): Exchange = connecting.withLock {
        var isReached = false
        var result = Exchange.FAILED
        attempt {
            withTimeoutOrNull(ONCE_LIMIT) {
                connect(pairing) {
                    it.exchangeOnce()
                    isReached = it.isJoined
                    result = when {
                        it.hasOtherVersion -> Exchange.OTHER_VERSION
                        it.isJoined -> Exchange.DONE
                        else -> Exchange.FAILED
                    }
                    synced = it.agreed
                }
            }
        }
        if (!isReached) mutableStatus.value = SyncStatus.OFFLINE
        result
    }

    /** What is still waiting goes as the app goes away, but not to the room of a code that has been left. */
    private suspend fun flush(pairing: Pairing) {
        val current = pairings.pairing.first()
        if (current?.code != pairing.code || !current.isConfirmed) return
        // With nothing exchanged yet it is not known what the relay has.
        if (guarded { synced == null || tables.read(pairing.device) != synced } == true) {
            withTimeoutOrNull(FLUSH_LIMIT) { exchange(pairing) }
        }
    }

    /** `null` if [block] failed, which is in the log then: the sync goes on. */
    private suspend fun <T> guarded(block: suspend () -> T): T? {
        var result: T? = null
        attempt { result = block() }
        return result
    }

    @Suppress("TooGenericExceptionCaught") // Whatever goes wrong has to get into the log.
    private suspend fun attempt(connect: suspend () -> Unit) {
        try {
            connect()
        } catch (failure: RelayFailure) {
            // No network: the next attempt may succeed.
            log.add(failure)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            log.add(SyncLogKind.FAILED, describeWithPlace(failure))
        }
    }

    private suspend fun connect(pairing: Pairing, talk: suspend (Conversation) -> Unit) {
        val secret = SyncSecret.parse(pairing.code) ?: return
        relay.connect(secret, pairing.device) { opened ->
            connection = opened
            try {
                log.add(SyncLogKind.SERVER_REACHED)
                talk(
                    Conversation(opened, pairing.device, tables, pairings, mutableStatus, log) { code ->
                        start(Pairing(code, isConfirmed = true))
                    },
                )
            } finally {
                connection = null
            }
        }
    }
}

/** Calls [onQuiet] when something was written, and then nothing more for a moment. */
private suspend fun SyncTables.watch(database: AppDatabase, onWrite: suspend () -> Unit, onQuiet: () -> Unit) = coroutineScope {
    val tables = database.invalidationTracker.createFlow("practices", "reminder_slots", "entries")
    val changes = merge(tables.map { }, prayers.map { })
    launch {
        // Without a connection too: the journal has to know what happened when.
        changes.conflate().collect {
            delay(CHANGE_PAUSE)
            onWrite()
        }
    }
    changes.collectLatest {
        delay(QUIET_TIME)
        onQuiet()
    }
}
