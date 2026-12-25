package hu.repassylaszlo.tawa.reminding

import androidx.compose.runtime.Composable

/**
 * How the start and the end are signalled, which each system has its own of: the [rows] that choose it, and what is
 * chosen in a word, `null` when they are silent.
 */
class SignalSettings(
    val chosen: @Composable (SittingSetup) -> String?,
    val rows: @Composable (SetupEditor) -> Unit,
    /** `null` where a sitting cannot turn it on. */
    val doNotDisturb: DoNotDisturbSetting? = null,
)

/** Whether a sitting turns Do Not Disturb on, the same for every practice, and the [row] that changes it. */
class DoNotDisturbSetting(val isOn: @Composable () -> Boolean, val row: @Composable () -> Unit)
