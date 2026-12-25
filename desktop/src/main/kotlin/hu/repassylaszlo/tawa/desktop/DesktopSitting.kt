package hu.repassylaszlo.tawa.desktop

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.reminding.SittingCue
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingSignals
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Well under the shortest time after which the system turns the screen off. */
private val AWAKE_PERIOD = 25.seconds

/** Tells the system that the PC is in use, once. */
fun keepAwake() {
    if (isLinux) return keepLinuxAwake()
    Kernel32.INSTANCE.SetThreadExecutionState(WinBase.ES_SYSTEM_REQUIRED or WinBase.ES_DISPLAY_REQUIRED)
}

/** A small file for each text. */
class FileSittingDisk(private val folder: DataFolder) : SittingDisk {
    /** The clock of a sitting is that of the PC, which never starts anew. */
    override val boot: Int = 0

    override fun read(key: String): String? = file(key).takeIf { it.exists() }?.readText()

    override fun write(key: String, value: String?) {
        val file = file(key)
        if (value == null) {
            file.delete()
            return
        }
        // Never half written, even if the PC goes off now.
        val draft = folder.resolve("${file.name}.new")
        draft.writeText(value)
        Files.move(draft.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun file(key: String) = folder.resolve("sitting-$key.json")
}

/**
 * The PC's signals: only the gong, and only while the app runs. Vibration and Do Not Disturb are the phone's.
 */
class DesktopSittingSignals(
    private val gong: Gong,
    private val scope: CoroutineScope,
    private val keepAwake: () -> Unit,
) : SittingSignals {
    private var awake: Job? = null

    /** The app and the open timer screen both report the end. */
    private var finished = 0L

    override fun signalStart(cue: SittingCue) {
        if (cue.isHeardOnPc) gong.play(cue.sound)
    }

    override fun scheduleEnd(endAt: Long, name: String?) = Unit

    override fun scheduleMark(at: Long?) = Unit

    /** Turned on by itself, so it does not matter whether the start and the end are heard. */
    override fun mark(cue: SittingCue) = gong.play(cue.sound)

    override fun keepAlive(name: String?, leftMillis: Long) {
        awake?.cancel()
        awake = scope.launch {
            withTimeoutOrNull(leftMillis.milliseconds) {
                while (true) {
                    keepAwake()
                    delay(AWAKE_PERIOD)
                }
            }
        }
    }

    override fun finish(endAt: Long, name: String?, cue: SittingCue) {
        if (finished == endAt) return
        finished = endAt
        signalStart(cue)
    }

    override fun silence(endAt: Long) {
        finished = endAt
        awake?.cancel()
        gong.stop()
    }

    override fun beginQuiet(endAt: Long) = Unit

    override fun endQuiet() = Unit

    override fun endQuietIfOver() = Unit
}
