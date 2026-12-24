package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.SoundPreview
import java.io.BufferedInputStream
import java.io.IOException
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent
import javax.sound.sampled.LineUnavailableException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The sounds of the Android app. A new one cuts off the one before. */
class Gong(private val scope: CoroutineScope) : SoundPreview {
    private var playing: Clip? = null

    @Suppress("InjectDispatcher")
    override fun play(sound: GongSound) {
        scope.launch(Dispatchers.IO) {
            try {
                start(sound)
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
    private fun start(sound: GongSound) {
        stop()
        val file = checkNotNull(Gong::class.java.getResourceAsStream("/tawa/${sound.file}.wav")) {
            "$sound is not in the jar"
        }
        val clip = AudioSystem.getClip()
        clip.addLineListener { if (it.type == LineEvent.Type.STOP) clip.close() }
        AudioSystem.getAudioInputStream(BufferedInputStream(file)).use(clip::open)
        playing = clip
        clip.start()
    }

    @Synchronized
    override fun stop() {
        playing?.close()
        playing = null
    }
}
