package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.onboarding.OnboardingRoute
import hu.repassylaszlo.tawa.practice.PracticeEditorRoute
import hu.repassylaszlo.tawa.practice.PracticeListRoute
import hu.repassylaszlo.tawa.practice.PresetsRoute
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SettingsRoute
import hu.repassylaszlo.tawa.reminding.SittingNotifications
import hu.repassylaszlo.tawa.reminding.SittingQuestion
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerRoute
import hu.repassylaszlo.tawa.scheduling.ReplanOnResumeObserver
import hu.repassylaszlo.tawa.tracking.MantrasRoute
import hu.repassylaszlo.tawa.tracking.StatisticsRoute
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The single launcher Activity. Hosts the main screens, the practice list, and the editor. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var replanOnResumeObserver: ReplanOnResumeObserver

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
                FirstRunGate(openToday = openToday, resetToTodaySignal = resetToTodaySignal)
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

private val TODAY = TawaRoute.Main(MainScreen.REMINDERS)

/** Whether a tap on a notification started the app, and not a return to it from the recent apps. */
private fun Intent.isNotificationTap(): Boolean =
    flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 &&
        (
            action == SittingNotifications.ACTION_TAP ||
                getBooleanExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, false)
            )

private sealed interface TawaRoute : java.io.Serializable {
    /** One of the screens in the menu. */
    data class Main(val screen: MainScreen) : TawaRoute

    data object PracticeList : TawaRoute

    /**
     * The preset picker after the first start; [origin] is Settings, or that of the add-practice editor it was
     * opened from.
     */
    data class Presets(val origin: EditorOrigin) : TawaRoute

    enum class EditorOrigin { PracticeList, Onboarding, Today, Mantras, Settings }

    data class PracticeEditor(val practiceId: Long?, val origin: EditorOrigin = EditorOrigin.PracticeList) : TawaRoute
}

/** [TawaRoute.PracticeList] is opened from Today and returns to it. [onScreen] gets each main screen shown. */
@Composable
private fun TawaApp(
    startRoute: TawaRoute,
    onScreen: (MainScreen) -> Unit,
    resetToTodaySignal: Int = 0,
) {
    var route by rememberSaveable { mutableStateOf(startRoute) }
    if (resetToTodaySignal > 0) OpenTodayEffect(resetToTodaySignal) { route = TODAY }
    val sittingViewModel: SittingViewModel = hiltViewModel()
    SittingQuestion(sittingViewModel)
    when (val current = route) {
        is TawaRoute.Main -> {
            LaunchedEffect(current.screen) { onScreen(current.screen) }
            MainMenu(current.screen, onSelect = { route = TawaRoute.Main(it) }) {
                MainRoute(current.screen, sittingViewModel, onNavigate = { route = it })
            }
        }

        is TawaRoute.Presets -> PresetsRoute(
            onDone = { route = leaveEditorTo(current.origin) },
            onBack = {
                route = when (current.origin) {
                    TawaRoute.EditorOrigin.Settings -> TawaRoute.Main(MainScreen.SETTINGS)
                    else -> TawaRoute.PracticeEditor(practiceId = null, origin = current.origin)
                }
            },
        )

        is TawaRoute.PracticeList -> PracticeListRoute(
            onBack = { route = TODAY },
            onCreatePractice = { route = TawaRoute.PracticeEditor(practiceId = null) },
            onEditPractice = { practiceId -> route = TawaRoute.PracticeEditor(practiceId) },
        )

        is TawaRoute.PracticeEditor -> {
            val leaveTo = leaveEditorTo(current.origin)
            PracticeEditorRoute(
                practiceId = current.practiceId,
                onDone = { route = leaveTo },
                onBack = { route = leaveTo },
                onOpenPresets = { route = TawaRoute.Presets(current.origin) },
            )
        }
    }
}

@Composable
private fun MainRoute(screen: MainScreen, sittingViewModel: SittingViewModel, onNavigate: (TawaRoute) -> Unit) {
    when (screen) {
        MainScreen.TIMER -> TimerRoute(sittingViewModel)

        MainScreen.MANTRAS -> MantrasRoute(
            onEdit = { onNavigate(TawaRoute.PracticeEditor(it, TawaRoute.EditorOrigin.Mantras)) },
        )

        MainScreen.STATISTICS -> StatisticsRoute()

        MainScreen.SETTINGS -> SettingsRoute(
            onOpenPresets = { onNavigate(TawaRoute.Presets(TawaRoute.EditorOrigin.Settings)) },
        )

        MainScreen.REMINDERS -> TodayRoute(
            onManagePractices = { onNavigate(TawaRoute.PracticeList) },
            // The editor's exits follow `origin`, so it has to be Today.
            onAddPractice = {
                onNavigate(TawaRoute.PracticeEditor(practiceId = null, origin = TawaRoute.EditorOrigin.Today))
            },
            onStartSitting = { row, slot ->
                sittingViewModel.startSlot(row.practiceId, slot.slotId)
                onNavigate(TawaRoute.Main(MainScreen.TIMER))
            },
        )
    }
}

private fun leaveEditorTo(origin: TawaRoute.EditorOrigin): TawaRoute = when (origin) {
    TawaRoute.EditorOrigin.PracticeList -> TawaRoute.PracticeList
    TawaRoute.EditorOrigin.Mantras -> TawaRoute.Main(MainScreen.MANTRAS)
    // Settings too: what the presets added is on Today.
    TawaRoute.EditorOrigin.Onboarding,
    TawaRoute.EditorOrigin.Today,
    TawaRoute.EditorOrigin.Settings,
    -> TODAY
}

/**
 * Goes to Today, on the present day, at each new [signal]. Its own composable, so that [TodayViewModel] is only created
 * once a tap has happened.
 */
@Composable
private fun OpenTodayEffect(signal: Int, onLandOnToday: () -> Unit) {
    val todayViewModel: TodayViewModel = hiltViewModel()
    LaunchedEffect(signal) {
        onLandOnToday()
        todayViewModel.showToday()
    }
}

@HiltViewModel
internal class FirstRunGateViewModel @Inject constructor(
    private val settingsStore: ReminderSettingsStore,
) : ViewModel() {
    /** `null` until the settings are read. */
    val startupState: StateFlow<StartupState?> =
        combine(settingsStore.onboardingDone, settingsStore.lastScreen, ::StartupState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun remember(screen: MainScreen) {
        viewModelScope.launch { settingsStore.setLastScreen(screen) }
    }
}

internal data class StartupState(val onboardingDone: Boolean, val lastScreen: MainScreen)

/** [openToday]: the app was started from a notification, so it does not open on the last screen. */
@Composable
private fun FirstRunGate(
    openToday: Boolean,
    resetToTodaySignal: Int,
    viewModel: FirstRunGateViewModel = hiltViewModel(),
) {
    val startupState by viewModel.startupState.collectAsState()
    // Set at once, before the flag is written, so the first pages cannot flash again.
    var firstRoute by rememberSaveable { mutableStateOf<TawaRoute?>(if (openToday) TODAY else null) }
    when (val state = startupState) {
        // Nothing to draw yet: the window background already has the right colour.
        null -> Unit
        else -> if (state.onboardingDone) {
            TawaApp(
                startRoute = firstRoute ?: TawaRoute.Main(state.lastScreen),
                onScreen = viewModel::remember,
                resetToTodaySignal = resetToTodaySignal,
            )
        } else {
            OnboardingRoute(
                onFinished = { usesPresets ->
                    if (!usesPresets) {
                        firstRoute = TawaRoute.PracticeEditor(
                            practiceId = null,
                            origin = TawaRoute.EditorOrigin.Onboarding,
                        )
                    }
                },
            )
        }
    }
}
