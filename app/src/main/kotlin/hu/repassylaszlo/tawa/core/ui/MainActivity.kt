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
import hu.repassylaszlo.tawa.reminding.SittingQuestion
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerRoute
import hu.repassylaszlo.tawa.scheduling.ReplanOnResumeObserver
import hu.repassylaszlo.tawa.tracking.StatisticsRoute
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The single launcher Activity. Hosts the Today screen, the practice list, and the editor. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var replanOnResumeObserver: ReplanOnResumeObserver

    /** Counts the notification taps that arrived while the app was open; [TawaApp] goes to Today at each new value. */
    private var resetToTodaySignal by mutableStateOf(0)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Follows the phone's light or dark setting; without the scrim the tab bar's own colour reaches the
        // edge.
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        lifecycle.addObserver(replanOnResumeObserver)
        setContent {
            TawaTheme {
                FirstRunGate(resetToTodaySignal = resetToTodaySignal)
            }
        }
    }

    /**
     * `FLAG_ACTIVITY_SINGLE_TOP` brings a notification tap here when the app is already open; a cold start is on Today
     * anyway.
     */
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

private sealed interface TawaRoute : java.io.Serializable {
    /** The four screens with the tab bar under them; [Today] is the Reminders one. */
    sealed interface Tab : TawaRoute

    data object Today : Tab
    data object PracticeList : TawaRoute

    data object Timer : Tab
    data object Statistics : Tab
    data object Settings : Tab

    /**
     * The preset picker after the first start; [origin] is Settings, or that of the add-practice editor it was
     * opened from.
     */
    data class Presets(val origin: EditorOrigin) : TawaRoute

    enum class EditorOrigin { PracticeList, Onboarding, Today, Settings }

    data class PracticeEditor(val practiceId: Long?, val origin: EditorOrigin = EditorOrigin.PracticeList) : TawaRoute
}

/** Today is the home screen; [TawaRoute.PracticeList] is opened from it and returns to it. */
@Composable
private fun TawaApp(
    startRoute: TawaRoute = TawaRoute.Today,
    resetToTodaySignal: Int = 0,
) {
    var route by rememberSaveable { mutableStateOf(startRoute) }
    if (resetToTodaySignal > 0) OpenTodayEffect(resetToTodaySignal) { route = TawaRoute.Today }
    val sittingViewModel: SittingViewModel = hiltViewModel()
    SittingQuestion(sittingViewModel)
    when (val current = route) {
        is TawaRoute.Tab -> TabRoute(current, sittingViewModel, onNavigate = { route = it })

        is TawaRoute.Presets -> PresetsRoute(
            onDone = { route = leaveEditorTo(current.origin) },
            onBack = {
                route = when (current.origin) {
                    TawaRoute.EditorOrigin.Settings -> TawaRoute.Settings
                    else -> TawaRoute.PracticeEditor(practiceId = null, origin = current.origin)
                }
            },
        )

        is TawaRoute.PracticeList -> PracticeListRoute(
            onBack = { route = TawaRoute.Today },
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

/** One of the tabs, with the bar that leads to the others. */
@Composable
private fun TabRoute(
    current: TawaRoute.Tab,
    sittingViewModel: SittingViewModel,
    onNavigate: (TawaRoute) -> Unit,
) {
    val onSelectTab: (MainTab) -> Unit = { tab ->
        val route = when (tab) {
            MainTab.REMINDERS -> TawaRoute.Today
            MainTab.TIMER -> TawaRoute.Timer
            MainTab.STATISTICS -> TawaRoute.Statistics
            MainTab.SETTINGS -> TawaRoute.Settings
        }
        onNavigate(route)
    }
    when (current) {
        is TawaRoute.Timer -> MainTabs(MainTab.TIMER, onSelectTab) {
            TimerRoute(sittingViewModel, onBack = { onNavigate(TawaRoute.Today) })
        }

        is TawaRoute.Statistics -> MainTabs(MainTab.STATISTICS, onSelectTab) {
            StatisticsRoute(onBack = { onNavigate(TawaRoute.Today) })
        }

        is TawaRoute.Settings -> MainTabs(MainTab.SETTINGS, onSelectTab) {
            SettingsRoute(
                onBack = { onNavigate(TawaRoute.Today) },
                onOpenPresets = { onNavigate(TawaRoute.Presets(TawaRoute.EditorOrigin.Settings)) },
            )
        }

        is TawaRoute.Today -> MainTabs(MainTab.REMINDERS, onSelectTab) {
            TodayRoute(
                onManagePractices = { onNavigate(TawaRoute.PracticeList) },
                // The editor's exits follow `origin`, so it has to be Today.
                onAddPractice = {
                    onNavigate(TawaRoute.PracticeEditor(practiceId = null, origin = TawaRoute.EditorOrigin.Today))
                },
                onStartSitting = { row, slot ->
                    sittingViewModel.startSlot(row.practiceId, slot.slotId)
                    onNavigate(TawaRoute.Timer)
                },
            )
        }
    }
}

private fun leaveEditorTo(origin: TawaRoute.EditorOrigin): TawaRoute = when (origin) {
    TawaRoute.EditorOrigin.PracticeList -> TawaRoute.PracticeList
    // Settings too: what the presets added is on Today.
    TawaRoute.EditorOrigin.Onboarding,
    TawaRoute.EditorOrigin.Today,
    TawaRoute.EditorOrigin.Settings,
    -> TawaRoute.Today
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
    settingsStore: ReminderSettingsStore,
) : ViewModel() {
    /** `null` until the flag is read. */
    val startupState: StateFlow<StartupState?> =
        settingsStore.onboardingDone
            .map { onboardingDone -> StartupState(onboardingDone = onboardingDone) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

internal data class StartupState(val onboardingDone: Boolean)

@Composable
private fun FirstRunGate(
    viewModel: FirstRunGateViewModel = hiltViewModel(),
    resetToTodaySignal: Int = 0,
) {
    val startupState by viewModel.startupState.collectAsState()
    // Set at once, before the flag is written, so the first pages cannot flash again.
    var startRoute by rememberSaveable { mutableStateOf<TawaRoute>(TawaRoute.Today) }
    when (val state = startupState) {
        // Nothing to draw yet: the window background already has the right colour.
        null -> Unit
        else -> if (state.onboardingDone) {
            TawaApp(startRoute = startRoute, resetToTodaySignal = resetToTodaySignal)
        } else {
            OnboardingRoute(
                onFinished = { usesPresets ->
                    if (!usesPresets) {
                        startRoute = TawaRoute.PracticeEditor(
                            practiceId = null,
                            origin = TawaRoute.EditorOrigin.Onboarding,
                        )
                    }
                },
            )
        }
    }
}
