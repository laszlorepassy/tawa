package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity
import hu.repassylaszlo.tawa.domain.model.MAX_TIMER_MINUTES
import hu.repassylaszlo.tawa.sync.JoinResult
import hu.repassylaszlo.tawa.sync.SyncLogKind
import hu.repassylaszlo.tawa.sync.SyncSecret
import hu.repassylaszlo.tawa.sync.SyncStatus
import hu.repassylaszlo.tawa.sync.UnreadableMessage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalTime
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val WAIT_MILLIS = 40_000L

/** Not below the pause between two sends. */
private val CHECK_EVERY = 11.seconds

/** The whole way from one database to the other. `TAWA_TEST_RELAY` can name the real relay, as run by wrangler. */
class SyncRelayTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the phone scans the code, and then every change goes over`() = connected(2) { (phone, pc) ->
        phone.addPractice("Shiné")
        val code = pc.offer()
        assertEquals(JoinResult.NOT_A_CODE, phone.graph.sync.accept("https://example.org"))
        assertEquals(JoinResult.JOINED, phone.graph.sync.accept(code))
        await { pc.names() == listOf("Shiné") }
        await { pc.graph.sync.pairing.first()?.isConfirmed == true }
        await { listOf(phone, pc).all { it.graph.sync.status.value != SyncStatus.OFFLINE } }

        pc.addPractice("Vajrasattva")
        await { phone.names() == listOf("Shiné", "Vajrasattva") }
    }

    @Test
    fun `the longest sittings and the malas from before the app go over, up and down`() = connected(2) { (phone, pc) ->
        val id = phone.addPractice("Mantra", LocalTime(8, 0), type = "COUNT")
        phone.graph.sync.accept(pc.offer())
        await { pc.names() == listOf("Mantra") }
        val here = phone.graph.repository
        val there = pc.graph.repository
        val copy = pc.graph.database.practiceDao().findAllSnapshot().single().id

        here.update(checkNotNull(here.findById(id)), here.findSlotsFor(id), 50_000)
        here.setTimerMinutes(id, MAX_TIMER_MINUTES)
        // The two changes may come over one after the other.
        await { there.findEarlierMalas(copy) == 50_000 && there.findById(copy)?.timerMinutes == MAX_TIMER_MINUTES }

        there.update(checkNotNull(there.findById(copy)), there.findSlotsFor(copy), 7)
        await { here.findEarlierMalas(id) == 7 }
        for (malas in listOf(9, 4, 0)) {
            pc.graph.counter.setDay(copy, TODAY, malas)
            await { phone.entries(id).sumOf { it.value ?: 0 } == malas }
        }
        assertEquals(7, here.findEarlierMalas(id))
    }

    @Test
    fun `any number of devices join, whichever shows the code, and one can leave`() = connected(4) { devices ->
        val (phone, pc, tablet) = devices
        val laptop = devices.last()
        devices.forEachIndexed { number, device -> device.addPractice("Practice $number") }
        // The text of the code may come over in a mail.
        assertEquals(JoinResult.JOINED, pc.graph.sync.accept(" " + phone.offer().chunked(20).joinToString("\n") + "\n"))
        await { listOf(phone, pc).all { it.names().size == 2 } }
        // One that is in shows its code to a new one.
        assertEquals(JoinResult.JOINED, tablet.graph.sync.accept(checkNotNull(pc.graph.sync.pairing.first()).code))
        await { listOf(phone, pc, tablet).all { it.names().size == 3 } }
        // The new one shows its own code to one that is in: it comes over to the others.
        assertEquals(JoinResult.JOINED, phone.graph.sync.accept(laptop.offer()))
        await { devices.all { it.names().size == 4 } }
        assertEquals(1, devices.map { it.graph.sync.pairing.first()?.code }.toSet().size)

        tablet.graph.sync.unpair()
        await { tablet.graph.sync.pairing.first() == null }
        delay(500)
        laptop.addPractice("Practice 5")
        await { listOf(phone, pc, laptop).all { it.names().size == 5 } }
        assertEquals(4, tablet.names().size)
    }

    @Test
    fun `an answer given while the app is closed is sent in one go`() = relayed { url ->
        connected(1, url) { (pc) ->
            TestApp(folder.newFolder(), NOON, url).use { phone ->
                phone.graph.sync.accept(pc.offer())
                phone.addPractice("Shiné")
                phone.graph.sync.once()
                await { pc.names() == listOf("Shiné") }
            }
        }
    }

    @Test
    fun `what one device leaves at the relay reaches the other later`() = relayed { url ->
        TestApp(folder.newFolder(), NOON, url).use { phone ->
            val running = phone.scope.launch { phone.graph.sync.run() }
            connected(1, url) { (pc) ->
                phone.graph.sync.accept(pc.offer())
                await { pc.graph.sync.pairing.first()?.isConfirmed == true }
            }
            running.cancel()
            running.join()
            // The PC is closed: the phone records something, and closes too.
            phone.addPractice("Shiné")
            phone.graph.sync.once()
            assertTrue(SyncLogKind.STORED in phone.logged())
            val code = checkNotNull(phone.graph.sync.pairing.first()).code
            connected(1, url) { (tablet) ->
                tablet.graph.sync.accept(code)
                await { tablet.names() == listOf("Shiné") }
            }
        }
    }

    @Test
    fun `what waits to be sent goes when the app is closed`() = relayed { url ->
        TestApp(folder.newFolder(), NOON, url).use { phone ->
            connected(1, url) { (pc) ->
                phone.graph.sync.accept(pc.offer())
                phone.graph.sync.once()
                await { pc.graph.sync.pairing.first()?.isConfirmed == true }
            }
            val running = phone.scope.launch { phone.graph.sync.run() }
            await { phone.graph.sync.status.value == SyncStatus.WAITING }
            delay(5_000)
            phone.graph.sync.log.clear()
            // Closed before the change would be sent by itself.
            phone.addPractice("Shiné")
            assertFalse(SyncLogKind.STORED in phone.logged())
            val code = checkNotNull(phone.graph.sync.pairing.first()).code
            running.cancel()
            running.join()
            connected(1, url) { (tablet) ->
                tablet.graph.sync.accept(code)
                await { tablet.names() == listOf("Shiné") }
            }
        }
    }

    @Test
    fun `a database that cannot be read does not stop the sync`() = connected(2) { (phone, pc) ->
        phone.graph.sync.accept(pc.offer())
        await { pc.graph.sync.pairing.first()?.isConfirmed == true }
        // No app knows such a kind: reading the state of this device fails.
        val bad = SyncItemEntity("NO_SUCH_KIND", "x", "", 1, null, null, null)
        phone.graph.database.syncDao().saveItems(listOf(bad))
        phone.addPractice("Shiné")
        await { SyncLogKind.FAILED in phone.logged() }
        phone.graph.database.syncDao().deleteItems(listOf(bad))
        await { pc.names() == listOf("Shiné") }
    }

    @Test
    fun `a failed exchange is tried again soon`() {
        val relay = TestRelay()
        relayed(relay) { url ->
            TestApp(folder.newFolder(), NOON, url).use { phone ->
                relay.refusals = 1
                // Much later than the test waits.
                phone.graph.sync.checkEvery = 10.minutes
                phone.graph.sync.retryAfter = listOf(1.seconds)
                phone.graph.sync.accept(SyncSecret.random().code)
                val running = phone.scope.launch { phone.graph.sync.run() }
                await { SyncLogKind.STORED in phone.logged() }
                assertTrue(SyncLogKind.NO_SERVER in phone.logged())
                running.cancel()
                running.join()
            }
        }
    }

    @Test
    fun `quitting sends what waits before the database is closed`() = relayed { url ->
        val phone = TestApp(folder.newFolder(), NOON, url)
        val secret = SyncSecret.random()
        phone.graph.sync.accept(secret.code)
        val running = phone.scope.launch { phone.graph.sync.run() }
        await { SyncLogKind.STORED in phone.logged() }
        phone.addPractice("Shiné")
        phone.graph.close(running)
        connected(1, url) { (tablet) ->
            tablet.graph.sync.accept(secret.code)
            await { tablet.names() == listOf("Shiné") }
        }
        phone.close()
    }

    @Test
    fun `what a newer app left at the relay is not written over`() {
        val relay = TestRelay()
        relayed(relay) { url ->
            TestApp(folder.newFolder(), NOON, url).use { phone ->
                val secret = SyncSecret.random()
                val newer = """{"type":"state","version":99,"items":[{"key":{"kind":"NEW_KIND","practice":"x"}}]}"""
                val sealed = secret.seal(newer.toByteArray()).toByteString()
                relay.kept[secret.room()] = sealed
                phone.addPractice("Shiné")
                phone.graph.sync.accept(secret.code)
                phone.graph.sync.once()
                assertTrue(SyncLogKind.OTHER_VERSION in phone.logged())
                assertFalse(SyncLogKind.STORED in phone.logged())
                assertEquals(sealed, relay.kept[secret.room()])
            }
        }
    }

    @Test
    fun `what an older app left at the relay is taken over and replaced`() {
        val relay = TestRelay()
        relayed(relay) { url ->
            TestApp(folder.newFolder(), NOON, url).use { phone ->
                val secret = SyncSecret.random()
                val practice = """{"type":"practice","name":"Old","colorArgb":0,"createdAt":"2026-01-01T00:00:00Z",""" +
                    """"timerMinutes":20,"practiceType":"TIMED","dailyGoal":1}"""
                val older = """{"type":"state","version":3,"items":[""" +
                    """{"key":{"kind":"PRACTICE","practice":"x"},"at":1,"content":$practice}]}"""
                relay.kept[secret.room()] = secret.seal(older.toByteArray()).toByteString()
                phone.graph.sync.accept(secret.code)
                phone.graph.sync.once()
                assertEquals(listOf("Old"), phone.names())
                assertFalse(SyncLogKind.OTHER_VERSION in phone.logged())
                val kept = secret.open(checkNotNull(relay.kept[secret.room()]).toByteArray()).decodeToString()
                assertTrue("\"version\":4" in kept)
            }
        }
    }

    @Test
    fun `the log says what happened, and that the relay could not be reached`() {
        connected(2) { (phone, pc) ->
            phone.graph.sync.accept(pc.offer())
            await { SyncLogKind.IN_SYNC in phone.logged() }
            assertTrue(phone.logged().containsAll(listOf(SyncLogKind.SERVER_REACHED, SyncLogKind.PEER_HERE)))
            phone.graph.sync.log.clear()
            assertEquals(emptyList(), phone.logged())
        }
        // Nothing listens there.
        runBlocking {
            connected(1, "ws://localhost:1") { (alone) ->
                alone.offer()
                await { alone.logged() == listOf(SyncLogKind.NO_SERVER) }
                val entry = alone.graph.sync.log.entries.first().single()
                assertTrue(entry.detail.isNotEmpty())
                assertFalse(Regex("[0-9a-f]{32}").containsMatchIn(entry.detail))
            }
        }
    }

    private suspend fun TestApp.logged() = graph.sync.log.entries.first().map { it.kind }

    @Test
    fun `only the other devices can read a message`() = runBlocking {
        val secret = SyncSecret.random()
        val message = "Om mani padme hum".toByteArray()
        val sealed = secret.seal(message)
        val scanned = checkNotNull(SyncSecret.parse(secret.code))
        assertContentEquals(message, scanned.open(sealed))
        assertEquals(secret.room(), scanned.room())
        assertNotEquals(sealed.toList(), secret.seal(message).toList())

        assertFailsWith<UnreadableMessage> { SyncSecret.random().open(sealed) }
        sealed[sealed.size / 2]++
        assertFailsWith<UnreadableMessage> { scanned.open(sealed) }
        assertNull(SyncSecret.parse("tawa-sync:1:AAAA"))
        assertNull(SyncSecret.parse("tawa-sync:1:***"))
    }

    private fun connected(size: Int, block: suspend (List<TestApp>) -> Unit) = relayed { connected(size, it, block) }

    private suspend fun connected(size: Int, url: String, block: suspend (List<TestApp>) -> Unit) {
        val apps = List(size) { TestApp(folder.newFolder(), LocalTime(12, it), url) }
        apps.forEach {
            it.graph.sync.checkEvery = CHECK_EVERY
            it.graph.sync.retryAfter = listOf(1.seconds)
        }
        val running = apps.map { app -> app.scope.launch { app.graph.sync.run() } }
        try {
            block(apps)
        } finally {
            running.forEach { it.cancel() }
            running.forEach { it.join() }
            apps.forEach { it.close() }
        }
    }

    private suspend fun TestApp.offer(): String {
        graph.sync.offer()
        return checkNotNull(graph.sync.pairing.first()).code
    }

    private fun relayed(block: suspend (String) -> Unit) {
        val real = System.getenv("TAWA_TEST_RELAY")
        if (real != null) runBlocking { block(real) } else relayed(TestRelay(), block)
    }

    /** For what only the copy of the relay can do: refuse, and show what it keeps. */
    private fun relayed(relay: TestRelay, block: suspend (String) -> Unit) = runBlocking {
        MockWebServer().use { server ->
            server.dispatcher = relay
            server.start()
            block("ws://localhost:${server.port}")
        }
    }

    private suspend fun TestApp.names() =
        graph.database.practiceDao().findAllSnapshot().map { it.name }.sorted()

    private suspend fun await(isDone: suspend () -> Boolean) {
        val isInTime = withTimeoutOrNull(WAIT_MILLIS) {
            while (!isDone()) delay(50)
            true
        }
        // Unlike withTimeout, this tells which line waited.
        assertTrue(isInTime == true)
    }
}

/** What `relay/relay.js` does. */
private class TestRelay : Dispatcher() {
    val kept = ConcurrentHashMap<String, ByteString>()

    /** So many of the next connections are turned away. */
    @Volatile
    var refusals = 0
    private val rooms = ConcurrentHashMap<String, CopyOnWriteArrayList<WebSocket>>()

    override fun dispatch(request: RecordedRequest): MockResponse {
        if (refusals > 0) {
            refusals--
            return MockResponse.Builder().code(503).build()
        }
        val room = request.url.encodedPathSegments[1]
        val sockets = rooms.getOrPut(room) { CopyOnWriteArrayList() }
        val listener = object : WebSocketListener() {
            private var isKept = false

            override fun onOpen(webSocket: WebSocket, response: Response) = synchronized(sockets) {
                kept[room]?.let { webSocket.send(it) }
                webSocket.send(if (sockets.isEmpty()) "gone" else "here")
                sockets.forEach { it.send("here") }
                sockets += webSocket
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text == "keep") isKept = true
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                sockets.filter { it !== webSocket }.forEach { it.send(bytes) }
                if (!isKept) return
                isKept = false
                kept[room] = bytes
                webSocket.send("stored")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) = synchronized(sockets) {
                webSocket.close(code, reason)
                sockets -= webSocket
                if (sockets.size == 1) sockets[0].send("gone")
            }
        }
        return MockResponse.Builder().webSocketUpgrade(listener).build()
    }
}
