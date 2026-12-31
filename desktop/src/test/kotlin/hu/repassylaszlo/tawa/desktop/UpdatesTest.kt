package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.update.DOWNLOAD_URL
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.HUNGARIAN_DOWNLOAD_URL
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.Release
import hu.repassylaszlo.tawa.update.ReleaseFile
import hu.repassylaszlo.tawa.update.Updates
import hu.repassylaszlo.tawa.update.downloadUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalTime
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private val INSTALLED = AppBuild(TODAY.minusDays(3))
private val LATEST = AppBuild(TODAY)

class UpdatesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val time = FakeTime(time = LocalTime(20, 0))
    private var asked = 0
    private var latest: Release? = Release("Tawa $TODAY")

    private fun updates(): Updates {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") }
        return Updates(store, LatestRelease { latest.also { asked++ } }, time)
    }

    private suspend fun Updates.offer() = check.first().offer(INSTALLED)

    @Test
    fun `it asks every two hours and remembers the answer`() = runBlocking {
        val updates = updates()
        time.time = LocalTime(9, 0)
        repeat(3) { updates.look(INSTALLED) }
        time.time = LocalTime(10, 59)
        updates.look(INSTALLED)
        assertEquals(1, asked)
        assertEquals(LATEST, updates.offer())

        time.time = LocalTime(11, 0)
        latest = Release("Tawa ${TODAY.plusDays(1)}")
        repeat(2) { updates.look(INSTALLED) }
        assertEquals(2, asked)
        assertEquals(AppBuild(TODAY.plusDays(1)), updates.offer())
    }

    @Test
    fun `a start asks again at once`() = runBlocking {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") }
        repeat(2) {
            val updates = Updates(store, LatestRelease { latest.also { asked++ } }, time)
            repeat(3) { updates.look(INSTALLED) }
        }
        assertEquals(2, asked)
    }

    @Test
    fun `calls at the same time ask once`() = runBlocking(Dispatchers.Default) {
        val updates = updates()
        List(20) { launch { updates.look(INSTALLED) } }.joinAll()
        assertEquals(1, asked)
    }

    @Test
    fun `a rebuilt release is told about, even if the notice of the one before was closed`() = runBlocking {
        val updates = updates()
        suspend fun publish(at: String) {
            latest = Release("Tawa $TODAY", "Version $TODAY.\n\nBuild time: $at")
            time.time = LocalTime(time.time.hour + 2, time.time.minute)
            updates.look(INSTALLED)
        }
        time.time = LocalTime(6, 0)
        publish("2026-12-23T08:00:00Z")
        val first = AppBuild(TODAY, Instant.parse("2026-12-23T08:00:00Z"))
        assertEquals(first, updates.offer())
        // The app that was just installed does not offer itself.
        assertNull(updates.check.first().offer(first))
        updates.dismiss(first)
        assertNull(updates.offer())

        publish("2026-12-23T11:00:00Z")
        val second = AppBuild(TODAY, Instant.parse("2026-12-23T11:00:00Z"))
        assertEquals(second, updates.offer())
        assertEquals(second, updates.check.first().offer(first))
    }

    @Test
    fun `the app in the tray asks too, without its window`() = runBlocking<Unit> {
        val asked = MutableStateFlow(0)
        val property = "jpackage.app-version"
        System.setProperty(property, INSTALLED.toString())
        try {
            val release = LatestRelease { latest.also { asked.value++ } }
            TestApp(folder.root, now = LocalTime(9, 0), release = release).use { app ->
                repeat(3) { app.tick() }
                app.tick(LocalTime(10, 59))
                withTimeout(10.seconds) { asked.first { it == 1 } }
                app.tick(LocalTime(11, 0))
                withTimeout(10.seconds) { asked.first { it == 2 } }
            }
        } finally {
            System.clearProperty(property)
        }
    }

    @Test
    fun `a failure is silent, not repeated at once, and forgets nothing`() = runBlocking {
        val updates = updates()
        updates.look(INSTALLED)
        time.date = TODAY.plusDays(1)
        latest = null
        repeat(2) { updates.look(INSTALLED) }
        assertEquals(2, asked)
        assertEquals(LATEST, updates.offer())
    }

    @Test
    fun `a notice shown by a start counts for the next start, and a later build starts again`() = runBlocking {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") }
        fun start(run: String) = Updates(store, LatestRelease { latest.also { asked++ } }, time, run)
        // The start that finds the build, and shows its notice.
        val first = start("first")
        first.look(INSTALLED)
        assertFalse(first.check.first().isOfferedBefore)
        first.noteOffered(LATEST)
        assertFalse(first.check.first().isOfferedBefore)
        // The next start: the notice was shown before, and the owner did not install the build.
        val second = start("second")
        second.look(INSTALLED)
        assertTrue(second.check.first().isOfferedBefore)
        // A later build is found by this start, and its notice is shown by it.
        latest = Release("Tawa ${TODAY.plusDays(1)}")
        second.refresh(INSTALLED)
        assertFalse(second.check.first().isOfferedBefore)
        second.noteOffered(AppBuild(TODAY.plusDays(1)))
        assertTrue(start("third").check.first().isOfferedBefore)
    }

    @Test
    fun `a build found by a start, whose notice is not shown, is not offered before`() = runBlocking {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") }
        Updates(store, LatestRelease { latest }, time, run = "first").look(INSTALLED)
        assertFalse(Updates(store, LatestRelease { latest }, time, run = "second").check.first().isOfferedBefore)
    }

    @Test
    fun `a closed notice stays closed`() = runBlocking {
        val updates = updates()
        updates.look(INSTALLED)
        updates.dismiss(LATEST)
        assertNull(updates.offer())
    }

    @Test
    fun `GitHub is asked without personal data, and only a good answer counts`() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val release = GitHubRelease(server.url("/latest").toString())
            val answer = """{"id": 1, "name": "Tawa 2026-12-23", "body": "A\r\nB", "draft": false}"""
            server.enqueue(MockResponse(body = answer))
            assertEquals(Release("Tawa 2026-12-23", "A\r\nB"), release.read())
            server.enqueue(MockResponse(body = """{"name": "Tawa 2026-12-23", "body": null}"""))
            assertEquals(Release("Tawa 2026-12-23"), release.read())
            assertEquals("Tawa", server.takeRequest().headers["User-Agent"])
            val time = "2026-12-23T18:30:05Z"
            val file = """"name": "a.apk", "browser_download_url": "https://x/a.apk", "updated_at": "$time""""
            // The second one is of an uploader that gave no checksum.
            val files = """[{$file, "digest": "sha256:0a1b"}, {$file, "digest": null}, {$file}, {}]"""
            server.enqueue(MockResponse(body = """{"name": "Tawa 2026-12-23", "assets": $files}"""))
            val uploaded = Instant.parse(time).toEpochMilliseconds()
            val whole = listOf(ReleaseFile("a.apk", "https://x/a.apk", "0a1b", uploaded))
            assertEquals(Release("Tawa 2026-12-23", files = whole), release.read())
            server.enqueue(MockResponse(code = 403, body = """{"message": "API rate limit exceeded"}"""))
            assertNull(release.read())
            for (body in listOf("", "<html>", "[]", """{"name": null}""", """{"name": {}}""")) {
                server.enqueue(MockResponse(body = body))
                assertNull(release.read(), body)
            }
        }
        // Nothing listens there.
        assertNull(GitHubRelease("http://localhost:1/latest").read())
    }

    @Test
    fun `the download page is in the language of the app`() {
        assertEquals(HUNGARIAN_DOWNLOAD_URL, downloadUrl(AppLocale("hu-HU")))
        assertEquals(DOWNLOAD_URL, downloadUrl(AppLocale("en-US")))
    }
}
