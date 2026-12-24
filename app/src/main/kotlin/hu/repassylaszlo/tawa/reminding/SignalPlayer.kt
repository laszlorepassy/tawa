package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.annotation.RawRes
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.repassylaszlo.tawa.R
import javax.inject.Inject
import javax.inject.Singleton

private const val BUZZ_MILLIS = 400L
private const val PAUSE_MILLIS = 200L
private val VIBRATION = longArrayOf(0, BUZZ_MILLIS, PAUSE_MILLIS, BUZZ_MILLIS)

/** Alarm usage: heard at alarm volume, and in Do Not Disturb too. */
internal val SIGNAL_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/** Gives the start and the end signal alike, one at a time. For the main thread. */
internal object SignalPlayer {
    private var player: MediaPlayer? = null
    private var onEnd: ((completed: Boolean) -> Unit)? = null

    /** [onEnd] is told whether the signal was given in full, or cut short by [stop] or by the next one. */
    fun play(context: Context, cue: SittingCue, onEnd: (completed: Boolean) -> Unit = {}) {
        stop()
        this.onEnd = onEnd
        if (cue.signal.vibrates) vibrate(context)
        // `null` when there is no audio output.
        player = if (cue.signal.chimes) createPlayer(context, cue.sound) { end(completed = true) } else null
        player?.start() ?: end(completed = true)
    }

    fun stop() = end(completed = false)

    /** The variant for `VibrationAttributes` does not exist on Android 12. */
    @Suppress("DEPRECATION")
    fun vibrate(context: Context) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
            .vibrate(VibrationEffect.createWaveform(VIBRATION, -1), SIGNAL_ATTRIBUTES)
    }

    private fun end(completed: Boolean) {
        player?.release()
        player = null
        val ended = onEnd
        onEnd = null
        ended?.invoke(completed)
    }
}

/**
 * At the volume of the real signals, but apart from them: it cannot cut off the end of a sitting. For the main thread.
 */
@Singleton
class AndroidSoundPreview @Inject constructor(@param:ApplicationContext private val context: Context) : SoundPreview {
    private var player: MediaPlayer? = null

    override fun play(sound: GongSound) {
        stop()
        player = createPlayer(context, sound, onEnd = ::stop)?.also { it.start() }
    }

    override fun stop() {
        player?.release()
        player = null
    }
}

private fun createPlayer(context: Context, sound: GongSound, onEnd: () -> Unit): MediaPlayer? =
    MediaPlayer.create(context, sound.recording, SIGNAL_ATTRIBUTES, AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
        // To the last note with the phone locked.
        setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        setOnCompletionListener { onEnd() }
    }

@get:RawRes
private val GongSound.recording: Int
    get() = when (this) {
        GongSound.SMALL_BOWL -> R.raw.chime
        GongSound.LARGE_BOWL -> R.raw.large_bowl
        GongSound.GONG -> R.raw.gong
        GongSound.TEMPLE_BELL -> R.raw.temple_bell
        GongSound.TINGSHA -> R.raw.tingsha
    }
