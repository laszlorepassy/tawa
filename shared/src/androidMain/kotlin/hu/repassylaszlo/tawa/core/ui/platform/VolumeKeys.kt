package hu.repassylaszlo.tawa.core.ui.platform

import android.view.KeyEvent

/** An Activity that lets its screens use the volume buttons. */
interface VolumeKeysOwner {
    val volumeKeys: VolumeKeys
}

/**
 * Hands the volume buttons to the screen that asked for them. The Activity asks [take] about every key before the
 * system does, and only gets keys while it is in the foreground.
 */
class VolumeKeys {
    private var onPress: (() -> Unit)? = null

    fun listen(onPress: () -> Unit) {
        this.onPress = onPress
    }

    /** Does nothing if another screen listens by now. */
    fun stop(onPress: () -> Unit) {
        if (this.onPress === onPress) this.onPress = null
    }

    /**
     * Whether the key was used, so that the system must neither change the volume nor show its panel. A button held
     * down repeats itself, which counts as the one press it is.
     */
    fun take(keyCode: Int, action: Int, repeatCount: Int): Boolean {
        val listener = onPress
        if (listener == null || keyCode !in VOLUME_BUTTONS) return false
        if (action == KeyEvent.ACTION_DOWN && repeatCount == 0) listener()
        return true
    }

    private companion object {
        val VOLUME_BUTTONS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)
    }
}
