package hu.repassylaszlo.tawa.update

import hu.repassylaszlo.tawa.core.ioDispatcher
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.domain.AppBuild
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val DOWNLOAD_PERIOD: Duration = 1.hours

/** Why the app was not replaced; if it was, it does not live to hear of it. */
enum class InstallResult { NOT_NOW, FAILED }

/** What the system does for an app that installs its own new version. */
interface UpdateInstaller {
    /** `false` where this copy of the app cannot replace itself: the notice leads to the download page there. */
    val isAvailable: Boolean

    /** Whether the owner lets the app install; [askToAllow] opens the place where that can be given. */
    val isAllowed: Boolean

    /** Whether a download costs the owner nothing. */
    val isNetworkFree: Boolean

    /** Whether the app opens again by itself after the owner has it updated. */
    val reopens: Boolean

    /** The name of this system's file in the release of [version]. */
    fun fileName(version: String): String

    fun askToAllow()

    /**
     * [file]: the path of the downloaded file. [byUser]: at the push of the button, so the system may ask something.
     */
    suspend fun install(file: String, byUser: Boolean): InstallResult
}

/** For the copies of the app that are replaced by hand. */
object NoInstaller : UpdateInstaller {
    override val isAvailable = false
    override val isAllowed = false
    override val isNetworkFree = false
    override val reopens = false

    override fun fileName(version: String) = ""

    override fun askToAllow() = Unit

    override suspend fun install(file: String, byUser: Boolean) = InstallResult.FAILED
}

enum class UpdateStep {
    /** The build can be downloaded and installed. */
    FOUND,

    /** It is downloaded already. */
    READY,

    /** The owner asked for it, and it is being done. */
    WORKING,

    /** It did not work, or cannot be done here: it has to be installed by hand. */
    BY_HAND,
}

/**
 * Downloads the newer build that [updates] found and installs it: at the push of a button at once, by itself at the
 * next start of the app after its notice was shown, or else some days after the release, see
 * [hu.repassylaszlo.tawa.domain.UpdateCheck.isToInstall]. One for the whole app.
 */
class SelfUpdate(
    private val updates: Updates,
    private val installer: UpdateInstaller,
    private val download: UpdateStorage,
    private val timeProvider: TimeProvider,
) {
    private val lock = Mutex()
    private val isWorking = MutableStateFlow(false)

    /** The checksums of the file that is here, and of the one whose installation failed. */
    private val ready = MutableStateFlow<String?>(null)
    private val failed = MutableStateFlow<String?>(null)

    private val mutableIsAllowed = MutableStateFlow(installer.isAllowed)
    private var lastDownload: Instant? = null

    val isAvailable: Boolean get() = installer.isAvailable
    val reopens: Boolean get() = installer.reopens
    val isAllowed: StateFlow<Boolean> = mutableIsAllowed.asStateFlow()

    private val offered: Flow<ReleaseFile?> =
        combine(updates.check, updates.files) { check, files -> check.latest?.let { fileOf(it, files) } }

    val step: Flow<UpdateStep> = combine(offered, isWorking, ready, failed) { file, working, here, bad ->
        when {
            file == null || file.sha256 == bad -> UpdateStep.BY_HAND
            working -> UpdateStep.WORKING
            file.sha256 == here -> UpdateStep.READY
            else -> UpdateStep.FOUND
        }
    }

    private fun fileOf(build: AppBuild, files: List<ReleaseFile>): ReleaseFile? {
        if (!installer.isAvailable) return null
        val name = installer.fileName(build.version.toString())
        return files.firstOrNull { it.name == name }
    }

    private suspend fun newerFile(installed: AppBuild?): ReleaseFile? =
        updates.check.first().newer(installed)?.let { fileOf(it, updates.files.first()) }

    /** The permission is given in the system's settings, so it is read again when the app comes back from there. */
    fun refreshAllowed() {
        mutableIsAllowed.value = installer.isAllowed
    }

    fun askToAllow() = installer.askToAllow()

    /** Downloads the newer build, if there is one and that costs nothing. It may be called at any time. */
    suspend fun prepare(installed: AppBuild?) {
        if (!installer.isAvailable || !lock.tryLock()) return
        try {
            val file = newerFile(installed)
            when {
                // The installed one is the latest: its own file is not needed any more.
                file == null -> onDisk { download.clear() }
                ready.value == file.sha256 -> Unit
                onDisk { download.find(file) } != null -> ready.value = file.sha256
                mayDownload() -> {
                    lastDownload = timeProvider.now()
                    if (onDisk { download.fetch(file) } != null) ready.value = file.sha256
                }
            }
        } finally {
            lock.unlock()
        }
    }

    private fun mayDownload(): Boolean {
        val now = timeProvider.now()
        val isTooSoon = lastDownload?.let { it <= now && (now - it) < DOWNLOAD_PERIOD } == true
        return !isTooSoon && installer.isAllowed && installer.isNetworkFree
    }

    /** Installs the downloaded build if its time has come. [isUnused]: nobody would notice that the app closes. */
    suspend fun installIfDue(installed: AppBuild?, isUnused: () -> Boolean) {
        val mayInstall = installer.isAvailable && installer.isAllowed && isUnused()
        if (!mayInstall || !isDue(installed) || !lock.tryLock()) return
        try {
            updates.noteTry()
            val file = newerFile(installed)
            // The release may have been taken back or replaced since the last look.
            if (!updates.refresh(installed) || file == null || newerFile(installed) != file) return
            val here = onDisk { download.find(file) }
            // Something else deleted it: prepare() downloads it again.
            if (here == null) ready.value = null else if (isUnused()) installer.install(here, byUser = false)
        } finally {
            lock.unlock()
        }
    }

    private suspend fun isDue(installed: AppBuild?): Boolean {
        val file = newerFile(installed) ?: return false
        if (file.sha256 != ready.value || file.sha256 == failed.value) return false
        val uploaded = Instant.fromEpochMilliseconds(file.uploaded)
        return updates.check.first().isToInstall(installed, uploaded, timeProvider.now())
    }

    /** At the push of the button: at once, and on any network. */
    suspend fun installNow(installed: AppBuild?) {
        if (!installer.isAllowed) {
            installer.askToAllow()
            return
        }
        if (!isWorking.compareAndSet(expect = false, update = true)) return
        try {
            lock.withLock {
                // As in installIfDue; but without an answer the owner still gets the one that is offered.
                updates.refresh(installed)
                // Asked for by the owner, so also with the looking turned off.
                val latest = updates.check.first().latest
                if (installed == null || latest == null || !latest.isNewerThan(installed)) return
                val file = fileOf(latest, updates.files.first()) ?: return
                val here = onDisk { download.find(file) ?: download.fetch(file) }
                if (here != null) ready.value = file.sha256
                val result = here?.let { installer.install(it, byUser = true) }
                if (result == null || result == InstallResult.FAILED) failed.value = file.sha256
            }
        } finally {
            isWorking.value = false
        }
    }

    /** The storage answers `null` where the disk is full or the folder cannot be written. */
    @Suppress("InjectDispatcher") // The checksum of a whole installer takes a while.
    private suspend fun <T> onDisk(work: suspend () -> T): T = withContext(ioDispatcher) { work() }
}
