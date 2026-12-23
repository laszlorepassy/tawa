package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import hu.repassylaszlo.tawa.R

private const val BUZZ_MILLIS = 400L
private const val PAUSE_MILLIS = 200L
private val VIBRATION = longArrayOf(0, BUZZ_MILLIS, PAUSE_MILLIS, BUZZ_MILLIS)

/** How the start and the end of a sitting are signalled. The names are stored: see [SittingSettingsStore.signal]. */
enum class SittingSignal(val chimes: Boolean, val vibrates: Boolean) {
    CHIME(chimes = true, vibrates = false),
    VIBRATION(chimes = false, vibrates = true),
    CHIME_AND_VIBRATION(chimes = true, vibrates = true),
}

/** Alarm usage: heard at alarm volume, and in Do Not Disturb too. */
internal val SIGNAL_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

/** Gives the start and the end signal alike, one at a time. For the main thread. */
internal object SignalPlayer {
    private var chime: MediaPlayer? = null
    private var onEnd: ((completed: Boolean) -> Unit)? = null

    /** [onEnd] is told whether the signal was given in full, or cut short by [stop] or by the next one. */
    fun play(context: Context, signal: SittingSignal, onEnd: (completed: Boolean) -> Unit = {}) {
        stop()
        this.onEnd = onEnd
        if (signal.vibrates) vibrate(context)
        // `null` when there is no audio output.
        chime = if (signal.chimes) createChime(context) else null
        chime?.start() ?: end(completed = true)
    }

    fun stop() = end(completed = false)

    /** The variant for `VibrationAttributes` does not exist on Android 12. */
    @Suppress("DEPRECATION")
    fun vibrate(context: Context) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
            .vibrate(VibrationEffect.createWaveform(VIBRATION, -1), SIGNAL_ATTRIBUTES)
    }

    private fun createChime(context: Context): MediaPlayer? =
        MediaPlayer.create(context, R.raw.chime, SIGNAL_ATTRIBUTES, AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
            // To the last note with the phone locked.
            setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            setOnCompletionListener { end(completed = true) }
        }

    private fun end(completed: Boolean) {
        chime?.release()
        chime = null
        val ended = onEnd
        onEnd = null
        ended?.invoke(completed)
    }
}
