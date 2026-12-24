package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.ui.text.Str

/** The two signals of a sitting whose sounds are chosen apart. The gongs in between sound like the start. */
enum class SittingMoment(val soundTitle: Str) {
    START(Str.settings_sitting_sound_start),
    END(Str.settings_sitting_sound_end),
}

/**
 * The sounds to choose from. [file] is the name of the recording that `make_chime.py` calculates, without its
 * extension. The names are stored: see [SittingSettingsStore.sounds].
 */
enum class GongSound(val file: String, val label: Str) {
    SMALL_BOWL("chime", Str.gong_sound_small_bowl),
    LARGE_BOWL("large_bowl", Str.gong_sound_large_bowl),
    GONG("gong", Str.gong_sound_gong),
    TEMPLE_BELL("temple_bell", Str.gong_sound_temple_bell),
    TINGSHA("tingsha", Str.gong_sound_tingsha),
}

/** Lets a sound be heard while it is being chosen, one at a time. It does not touch the signals of a sitting. */
interface SoundPreview {
    fun play(sound: GongSound)

    fun stop()
}
