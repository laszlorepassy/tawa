package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.ui.platform.LocalViewModelFactory
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.reminding.GeneralSection
import hu.repassylaszlo.tawa.reminding.SettingsScreen
import hu.repassylaszlo.tawa.reminding.SittingNotifications
import hu.repassylaszlo.tawa.reminding.SittingSection
import hu.repassylaszlo.tawa.scheduling.ReplanOnResumeObserver
import javax.inject.Inject

/** The single launcher Activity. Hosts the main screens, the practice list, and the editor. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var replanOnResumeObserver: ReplanOnResumeObserver

    @Inject lateinit var viewModelFactory: HiltViewModelFactory

    /** Counts the notification taps that arrived while the app was open; [TawaApp] goes to Today at each new value. */
    private var resetToTodaySignal by mutableStateOf(0)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Follows the phone's light or dark setting; without the scrim the screen's own colour reaches the edge.
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        lifecycle.addObserver(replanOnResumeObserver)
        val openToday = savedInstanceState == null && intent.isNotificationTap()
        setContent {
            TawaTheme {
                CompositionLocalProvider(LocalViewModelFactory provides viewModelFactory) {
                    TawaApp(
                        settings = { onOpenPresets ->
                            SettingsScreen(general = { GeneralSection(onOpenPresets) }, sitting = { SittingSection() })
                        },
                        openToday = openToday,
                        resetToTodaySignal = resetToTodaySignal,
                    )
                }
            }
        }
    }

    /** `FLAG_ACTIVITY_SINGLE_TOP` brings a notification tap here when the app is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_FROM_REMINDER_NOTIFICATION, false)) {
            resetToTodaySignal++
        }
    }

    companion object {
        /** Set by a reminder notification, to tell a tap on it from any other start of this Activity. */
        const val EXTRA_FROM_REMINDER_NOTIFICATION = "hu.repassylaszlo.tawa.EXTRA_FROM_REMINDER_NOTIFICATION"
    }
}

/** Whether a tap on a notification started the app, and not a return to it from the recent apps. */
private fun Intent.isNotificationTap(): Boolean =
    flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 &&
        (
            action == SittingNotifications.ACTION_TAP ||
                getBooleanExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, false)
            )
