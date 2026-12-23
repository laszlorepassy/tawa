package hu.repassylaszlo.tawa.desktop

import java.io.BufferedInputStream
import java.io.IOException
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent
import javax.sound.sampled.LineUnavailableException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The singing bowl of the Android app. A new sound cuts off the one before. */
class Gong(private val scope: CoroutineScope) {
    private var playing: Clip? = null

    @Suppress("InjectDispatcher")
    fun play() {
        scope.launch(Dispatchers.IO) {
            try {
                start()
            } catch (_: LineUnavailableException) {
                // No sound device, or another program has it to itself.
                return@launch
            } catch (_: IllegalArgumentException) {
                // What Java throws when there is no device at all.
                return@launch
            } catch (_: IOException) {
                return@launch
            }
        }
    }

    @Synchronized
    private fun start() {
        stop()
        val file = checkNotNull(Gong::class.java.getResourceAsStream("/tawa/chime.wav")) {
            "The gong is not in the jar"
        }
        val clip = AudioSystem.getClip()
        clip.addLineListener { if (it.type == LineEvent.Type.STOP) clip.close() }
        AudioSystem.getAudioInputStream(BufferedInputStream(file)).use(clip::open)
        playing = clip
        clip.start()
    }

    @Synchronized
    fun stop() {
        playing?.close()
        playing = null
    }
}
