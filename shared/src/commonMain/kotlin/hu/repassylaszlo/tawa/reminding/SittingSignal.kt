package hu.repassylaszlo.tawa.reminding

/** How the start and the end of a sitting are signalled. The names are stored: see [SittingSettingsStore.signal]. */
enum class SittingSignal(val chimes: Boolean, val vibrates: Boolean) {
    CHIME(chimes = true, vibrates = false),
    VIBRATION(chimes = false, vibrates = true),
    CHIME_AND_VIBRATION(chimes = true, vibrates = true),
}
