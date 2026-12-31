package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.update.InstallResult
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.Release
import hu.repassylaszlo.tawa.update.ReleaseFile
import hu.repassylaszlo.tawa.update.SelfUpdate
import hu.repassylaszlo.tawa.update.UpdateDownload
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateStep
import hu.repassylaszlo.tawa.update.Updates
import java.io.File
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val CONTENT = "the new app"
private val INSTALLED = AppBuild(TODAY.minusDays(3))

/** Notes what it should install, and leaves the app running. */
class FakeInstaller(
    override var isAllowed: Boolean = true,
    override var isNetworkFree: Boolean = true,
    var result: InstallResult = InstallResult.NOT_NOW,
) : UpdateInstaller {
    val installed = mutableListOf<String>()
    var asked = 0

    override val isAvailable = true
    override val reopens = true

    override fun fileName(version: String) = "tawa-$version.bin"

    override fun askToAllow() {
        asked++
    }

    override suspend fun install(file: String, byUser: Boolean): InstallResult {
        installed += "${File(file).readText()}, ${if (byUser) "asked for" else "by itself"}"
        return result
    }
}

class SelfUpdateTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val time = FakeTime(time = LocalTime(20, 0))
    private val installer = FakeInstaller()
    private var latest: Release? = null

    private val store by lazy { PreferenceDataStoreFactory.create { folder.root.resolve("settings.preferences_pb") } }
    private val downloads by lazy { folder.root.resolve("updates") }
    private lateinit var updates: Updates
    private lateinit var selfUpdate: SelfUpdate

    /** Starts the app: each start has its own [Updates], and they share the store, as the starts of the app do. */
    private fun startApp(run: String) {
        updates = Updates(store, LatestRelease { latest }, time, run)
        selfUpdate = SelfUpdate(updates, installer, UpdateDownload(downloads), time)
    }

    @BeforeTest
    fun start() {
        server.start()
        latest = release(CONTENT)
        server.enqueue(MockResponse(body = CONTENT))
        startApp(run = "first")
    }

    @AfterTest
    fun stop() = server.close()

    /** Put up now. */
    private fun release(content: String): Release {
        val hash = MessageDigest.getInstance("SHA-256").digest(content.toByteArray())
        val sum = hash.joinToString("") { "%02x".format(it) }
        val file = ReleaseFile("tawa-$TODAY.bin", server.url("/file").toString(), sum, time.now().toEpochMilliseconds())
        return Release("Tawa $TODAY", files = listOf(file))
    }

    private suspend fun step() = selfUpdate.step.first()

    /** What the tray and the background work of the phone do. */
    private suspend fun work(isUnused: Boolean = true, installed: AppBuild = INSTALLED) {
        updates.look(installed)
        selfUpdate.prepare(installed)
        selfUpdate.installIfDue(installed) { isUnused }
    }

    @Test
    fun `it is downloaded at once, and installed two days later while the app is not used`() = runBlocking {
        work()
        assertEquals(UpdateStep.READY, step())
        time.date = TODAY.plusDays(1)
        work()
        time.date = TODAY.plusDays(2)
        work(isUnused = false)
        assertEquals(emptyList(), installer.installed)
        work()
        assertEquals(listOf("$CONTENT, by itself"), installer.installed)
        // Android did not let it: not again at once.
        work()
        assertEquals(1, installer.installed.size)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a release taken back or replaced in the meantime is not installed`() = runBlocking {
        work()
        time.date = TODAY.plusDays(2)
        updates.look(INSTALLED)
        latest = null
        selfUpdate.installIfDue(INSTALLED) { true }
        time.date = TODAY.plusDays(3)
        updates.look(INSTALLED)
        latest = release("the corrected app")
        selfUpdate.installIfDue(INSTALLED) { true }
        assertEquals(emptyList(), installer.installed)
    }

    @Test
    fun `the button does not wait, and needs no other network`() = runBlocking {
        installer.isNetworkFree = false
        work()
        assertEquals(UpdateStep.FOUND, step())
        assertEquals(0, server.requestCount)
        selfUpdate.installNow(INSTALLED)
        assertEquals(listOf("$CONTENT, asked for"), installer.installed)
        assertEquals(UpdateStep.READY, step())
    }

    @Test
    fun `what is here can be installed without a network`() = runBlocking {
        work()
        latest = null
        server.close()
        selfUpdate.installNow(INSTALLED)
        assertEquals(1, installer.installed.size)
    }

    @Test
    fun `a file that is not the promised one is not installed`() = runBlocking {
        latest = release("something else")
        work()
        assertEquals(UpdateStep.FOUND, step())
        server.enqueue(MockResponse(body = CONTENT))
        selfUpdate.installNow(INSTALLED)
        assertEquals(emptyList(), installer.installed)
        assertEquals(UpdateStep.BY_HAND, step())
        assertEquals(emptyList(), downloads.list().orEmpty().toList())
    }

    @Test
    fun `a failed installation leads to the download page`() = runBlocking {
        installer.result = InstallResult.FAILED
        updates.look(INSTALLED)
        selfUpdate.installNow(INSTALLED)
        assertEquals(UpdateStep.BY_HAND, step())
    }

    @Test
    fun `a build whose notice was shown in an earlier run is installed at the next start, without the delay`() =
        runBlocking {
            work()
            assertEquals(UpdateStep.READY, step())
            // Its notice is on the screen of this start.
            updates.noteOffered(AppBuild(TODAY))
            // The same start does not install it.
            work()
            assertEquals(emptyList(), installer.installed)
            time.date = TODAY.plusDays(1)
            startApp(run = "second")
            work()
            assertEquals(listOf("$CONTENT, by itself"), installer.installed)
        }

    @Test
    fun `a build whose notice was never shown is not installed at the next start`() = runBlocking {
        // Found, and downloaded, by a start that showed no notice: the delay still applies.
        work()
        time.date = TODAY.plusDays(1)
        startApp(run = "second")
        work()
        assertEquals(emptyList(), installer.installed)
        assertEquals(UpdateStep.READY, step())
    }

    @Test
    fun `without the permission the button asks for it`() = runBlocking {
        installer.isAllowed = false
        work()
        selfUpdate.installNow(INSTALLED)
        assertEquals(1, installer.asked)
        assertEquals(0, server.requestCount)
        installer.isAllowed = true
        selfUpdate.refreshAllowed()
        assertEquals(true, selfUpdate.isAllowed.value)
    }

    @Test
    fun `the file is deleted once it is installed`() = runBlocking {
        work()
        assertEquals(1, downloads.list()?.size)
        work(installed = AppBuild(TODAY))
        assertEquals(0, downloads.list()?.size)
    }

    @Test
    fun `the installer is told how to start the app again`() {
        val file = File("setup.exe")
        assertEquals(listOf("setup.exe", "/S", "/RESTART=window"), windowsCommand(file, byUser = true))
        assertEquals(listOf("setup.exe", "/S", "/RESTART=tray"), windowsCommand(file, byUser = false))
    }

    /** Programs in the place of the AppImages: each notes how it was started. */
    private fun app(name: String, code: Int = 0): File = folder.root.resolve(name).apply {
        writeText("#!/bin/sh\necho \"$name $*\" >> '${folder.root.resolve("starts")}'\nexit $code\n")
        setExecutable(true)
    }

    private fun replace(new: File, old: File, byUser: Boolean): List<String> {
        ProcessBuilder(linuxCommand(new, old, byUser)).start().waitFor()
        assertFalse(File("$old.new").exists())
        return folder.root.resolve("starts").readLines()
    }

    @Test
    fun `an AppImage is replaced by a new one that starts`() {
        assumeTrue(isLinux)
        val old = app("my old")
        val new = app("new").apply { setExecutable(false) }
        assertEquals(listOf("new --quit", "new --tray"), replace(new, old, byUser = false))
        assertEquals(new.readText(), old.readText())
        assertTrue(old.canExecute())
    }

    @Test
    fun `an AppImage that does not start leaves the old one there`() {
        assumeTrue(isLinux)
        val old = app("my old")
        assertEquals(listOf("new --quit", "my old "), replace(app("new", code = 1), old, byUser = true))
    }

    @Test
    fun `only an AppImage that is there can be replaced`() {
        val app = app("app")
        assertEquals(app, replaceableAppImage(app.path))
        assertEquals(null, replaceableAppImage(null))
        assertEquals(null, replaceableAppImage(folder.root.resolve("none").path))
    }

    @Test
    fun `a trial run leaves the installed app alone`() {
        assertEquals(false, updateInstaller(DataFolder(folder.root, isTrial = true)).isAvailable)
    }
}
