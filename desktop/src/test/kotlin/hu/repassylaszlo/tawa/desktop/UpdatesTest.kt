package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.update.DOWNLOAD_URL
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.HUNGARIAN_DOWNLOAD_URL
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.Updates
import hu.repassylaszlo.tawa.update.downloadUrl
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private val INSTALLED: LocalDate = TODAY.minusDays(3)

class UpdatesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val time = FakeTime(time = LocalTime.of(20, 0))
    private var asked = 0
    private var title: String? = "Tawa $TODAY"

    private fun updates(): Updates {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") }
        return Updates(store, LatestRelease { title.also { asked++ } }, time)
    }

    private suspend fun Updates.offer() = check.first().offer(INSTALLED)

    @Test
    fun `it asks once a day and remembers the answer`() = runBlocking {
        val updates = updates()
        repeat(3) { updates.look(INSTALLED) }
        assertEquals(1, asked)
        assertEquals(TODAY, updates.offer())

        time.date = TODAY.plusDays(1)
        title = "Tawa ${time.date}"
        repeat(2) { updates.look(INSTALLED) }
        assertEquals(2, asked)
        assertEquals(time.date, updates.offer())
    }

    @Test
    fun `a failure is silent, not repeated on that day, and forgets nothing`() = runBlocking {
        val updates = updates()
        updates.look(INSTALLED)
        time.date = TODAY.plusDays(1)
        title = null
        repeat(2) { updates.look(INSTALLED) }
        assertEquals(2, asked)
        assertEquals(TODAY, updates.offer())
    }

    @Test
    fun `turned off, it neither asks nor tells`() = runBlocking {
        val updates = updates()
        updates.look(INSTALLED)
        updates.setOn(false)
        assertNull(updates.offer())
        time.date = TODAY.plusDays(1)
        updates.look(INSTALLED)
        assertEquals(1, asked)
        updates.setOn(true)
        assertEquals(TODAY, updates.offer())
    }

    @Test
    fun `a closed notice stays closed`() = runBlocking {
        val updates = updates()
        updates.look(INSTALLED)
        updates.dismiss(TODAY)
        assertNull(updates.offer())
    }

    @Test
    fun `GitHub is asked without personal data, and only a good answer counts`() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val release = GitHubRelease(server.url("/latest").toString())
            server.enqueue(MockResponse(body = """{"id": 1, "name": "Tawa 2026-12-23", "draft": false}"""))
            assertEquals("Tawa 2026-12-23", release.title())
            assertEquals("Tawa", server.takeRequest().headers["User-Agent"])
            server.enqueue(MockResponse(code = 403, body = """{"message": "API rate limit exceeded"}"""))
            assertNull(release.title())
            for (body in listOf("", "<html>", "[]", """{"name": null}""", """{"name": {}}""")) {
                server.enqueue(MockResponse(body = body))
                assertNull(release.title(), body)
            }
        }
        // Nothing listens there.
        assertNull(GitHubRelease("http://localhost:1/latest").title())
    }

    @Test
    fun `the download page is in the language of the app`() {
        assertEquals(HUNGARIAN_DOWNLOAD_URL, downloadUrl(Locale.forLanguageTag("hu-HU")))
        assertEquals(DOWNLOAD_URL, downloadUrl(Locale.ENGLISH))
    }
}
