package hu.repassylaszlo.tawa.reminding

/** How the start and the end of a sitting are signalled. The names are stored: see [SittingSetup.signal]. */
enum class SittingSignal(val chimes: Boolean, val vibrates: Boolean) {
    CHIME(chimes = true, vibrates = false),
    VIBRATION(chimes = false, vibrates = true),
    CHIME_AND_VIBRATION(chimes = true, vibrates = true),
}

/** One signal as it is given: [sound] is heard only if [signal] chimes, and on the PC if [isHeardOnPc]. */
data class SittingCue(
    val signal: SittingSignal,
    val sound: GongSound = GongSound.SMALL_BOWL,
    val isHeardOnPc: Boolean = true,
)
