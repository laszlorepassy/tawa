package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.core.ui.component.PageWidth
import hu.repassylaszlo.tawa.core.ui.component.SettingsPage
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.onboarding.OnboardingRoute
import hu.repassylaszlo.tawa.portability.ExportRoute
import hu.repassylaszlo.tawa.practice.DefaultPractice
import hu.repassylaszlo.tawa.practice.PracticeEditorRoute
import hu.repassylaszlo.tawa.practice.PracticeListRoute
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingQuestion
import hu.repassylaszlo.tawa.reminding.SittingSettingsContent
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerRoute
import hu.repassylaszlo.tawa.sync.SyncScreen
import hu.repassylaszlo.tawa.sync.SyncViewModel
import hu.repassylaszlo.tawa.tracking.MantrasRoute
import hu.repassylaszlo.tawa.tracking.StatisticsRoute
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.LookForUpdates
import hu.repassylaszlo.tawa.update.UpdateNotice
import hu.repassylaszlo.tawa.update.UpdateViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private val TODAY = TawaRoute.Main(MainScreen.REMINDERS)

private sealed interface TawaRoute : java.io.Serializable {
    data class Main(val screen: MainScreen) : TawaRoute

    /** The page that leads to the main screens under it. */
    data object More : TawaRoute

    data object PracticeList : TawaRoute

    enum class EditorOrigin { PracticeList, Today, Mantras }

    data class PracticeEditor(val practiceId: Long?, val origin: EditorOrigin = EditorOrigin.PracticeList) : TawaRoute

    /** The settings behind the three dots of a screen, or behind a row of Settings; [from] is where they opened. */
    data class SittingSettings(val from: MainScreen) : TawaRoute

    data object ReminderSettings : TawaRoute
}

/**
 * The settings, which each system has its own of: the Settings [screen], the [signal] of the sittings and, on a
 * [phone], what else they have there, and those of the [reminders], `null` where there are none; and the row that scans
 * the code of another device, where there is a camera.
 */
class AppSettings(
    val screen: @Composable (onOpenSittings: () -> Unit) -> Unit,
    val signal: SignalSettings,
    val phone: (@Composable () -> Unit)? = null,
    val reminders: (@Composable () -> Unit)? = null,
    val scanSyncCode: @Composable (onCode: (String) -> Unit) -> Unit = {},
)

/** [TawaRoute.PracticeList] is opened from Today and returns to it. [onScreen] gets each main screen shown. */
@Composable
@Suppress("LongMethod")
private fun TawaNavigation(
    startRoute: TawaRoute,
    settings: AppSettings,
    onScreen: (MainScreen) -> Unit,
    resetToTodaySignal: Int = 0,
    openTimerSignal: Int = 0,
) {
    var route by rememberSaveable { mutableStateOf(startRoute) }
    val sittingViewModel: SittingViewModel = tawaViewModel()
    if (resetToTodaySignal > 0) OpenTodayEffect(resetToTodaySignal) { route = TODAY }
    // The timer shown for a reminder's sitting is not the screen to open the app on next time.
    var onReminderSitting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openTimerSignal) {
        if (openTimerSignal > 0) {
            onReminderSitting = true
            route = TawaRoute.Main(MainScreen.TIMER)
        }
    }
    SittingQuestion(sittingViewModel)
    val updateViewModel: UpdateViewModel = tawaViewModel()
    LookForUpdates(updateViewModel)
    val select: (MainScreen) -> Unit = {
        onReminderSitting = false
        route = TawaRoute.Main(it)
    }
    when (val current = route) {
        is TawaRoute.Main -> {
            LaunchedEffect(current.screen) {
                if (!(onReminderSitting && current.screen == MainScreen.TIMER)) onScreen(current.screen)
            }
            NavigationAndNotice(current.screen, sittingViewModel, updateViewModel, select, { route = TawaRoute.More }) {
                MainRoute(
                    current.screen, sittingViewModel, settings,
                    onNavigate = { route = it },
                    onSitting = { sitting ->
                        onReminderSitting = sitting
                        route = if (sitting) TawaRoute.Main(MainScreen.TIMER) else TODAY
                    },
                )
            }
        }

        is TawaRoute.More ->
            NavigationAndNotice(null, sittingViewModel, updateViewModel, select, onMore = {}) {
                MoreScreen(hasSync = tawaViewModel<SyncViewModel>().isAvailable, onSelect = select)
            }

        is TawaRoute.SittingSettings ->
            SittingSettingsRoute(settings, current.from, sittingViewModel) { route = TawaRoute.Main(current.from) }

        is TawaRoute.ReminderSettings -> ReminderSettingsRoute(settings, onBack = { route = TODAY })

        is TawaRoute.PracticeList -> PageWidth {
            PracticeListRoute(
                onBack = { route = TODAY },
                onCreatePractice = { route = TawaRoute.PracticeEditor(practiceId = null) },
                onEditPractice = { practiceId -> route = TawaRoute.PracticeEditor(practiceId) },
            )
        }

        is TawaRoute.PracticeEditor -> {
            val leaveTo = leaveEditorTo(current.origin)
            PageWidth {
                PracticeEditorRoute(
                    practiceId = current.practiceId,
                    onDone = { route = leaveTo },
                    onBack = { route = leaveTo },
                )
            }
        }
    }
}

@Composable
private fun SittingSettingsRoute(
    settings: AppSettings,
    from: MainScreen,
    sittings: SittingViewModel,
    onBack: () -> Unit,
) {
    val choice by sittings.choice.collectAsState()
    // From the timer they are those of the practice chosen there.
    val owner = if (from == MainScreen.TIMER) choice.owner() else null
    PageWidth {
        SettingsPage(stringResource(Str.sitting_settings), onBack) {
            SittingSettingsContent(owner, settings.signal, settings.phone)
        }
    }
}

@Composable
private fun ReminderSettingsRoute(settings: AppSettings, onBack: () -> Unit) =
    PageWidth {
        SettingsPage(stringResource(Str.today_reminder_settings), onBack, content = settings.reminders ?: {})
    }

/** [screen]: `null` on the page "More". */
@Composable
@Suppress("LongParameterList")
private fun NavigationAndNotice(
    screen: MainScreen?,
    sittings: SittingViewModel,
    updates: UpdateViewModel,
    onSelect: (MainScreen) -> Unit,
    onMore: () -> Unit,
    content: @Composable () -> Unit,
) {
    val isTimer = screen == MainScreen.TIMER
    val isUnderMore = screen?.isUnderMore == true
    // Before the content, whose own handlers come first.
    BackHandler(enabled = isUnderMore, onBack = onMore)
    MainNavigation(screen, onSelect, onMore, isHidden = isTimer && isInSitting(sittings)) {
        // The timer stays quiet: someone may be sitting in front of it.
        val notice: @Composable () -> Unit = { if (!isTimer) UpdateNotice(updates) }
        CompositionLocalProvider(
            LocalNotice provides notice,
            LocalBackToMore provides onMore.takeIf { isUnderMore },
        ) {
            // The ring of the timer has use for all the space.
            if (isTimer) content() else PageWidth(content)
        }
    }
}

/** Until the ended one is closed. */
@Composable
private fun isInSitting(sittings: SittingViewModel): Boolean {
    val running by sittings.running.collectAsState()
    val outcome by sittings.outcome.collectAsState()
    return running != null || outcome != null
}

@Composable
private fun MainRoute(
    screen: MainScreen,
    sittingViewModel: SittingViewModel,
    settings: AppSettings,
    onNavigate: (TawaRoute) -> Unit,
    /** `true` shows the timer for a reminder's sitting, `false` returns from it. */
    onSitting: (Boolean) -> Unit,
) {
    when (screen) {
        MainScreen.TIMER -> TimerRoute(
            sittingViewModel,
            settings.signal,
            onLeaveReminderSitting = { onSitting(false) },
            onOpenSettings = { onNavigate(TawaRoute.SittingSettings(from = screen)) },
        )

        MainScreen.MANTRAS -> MantrasRoute(
            onEdit = { onNavigate(TawaRoute.PracticeEditor(it, TawaRoute.EditorOrigin.Mantras)) },
        )

        MainScreen.STATISTICS -> StatisticsRoute()

        MainScreen.EXPORT -> ExportRoute()

        MainScreen.SYNC -> SyncScreen(settings.scanSyncCode)

        MainScreen.SETTINGS -> settings.screen { onNavigate(TawaRoute.SittingSettings(from = screen)) }

        MainScreen.ABOUT -> AboutScreen()

        MainScreen.REMINDERS -> TodayRoute(
            onManagePractices = { onNavigate(TawaRoute.PracticeList) },
            // The editor's exits follow `origin`, so it has to be Today.
            onAddPractice = {
                onNavigate(TawaRoute.PracticeEditor(practiceId = null, origin = TawaRoute.EditorOrigin.Today))
            },
            onOpenSettings = { onNavigate(TawaRoute.ReminderSettings) }.takeIf { settings.reminders != null },
            onStartSitting = { row, slot ->
                sittingViewModel.startSlot(row.practiceId, slot.slotId)
                onSitting(true)
            },
        )
    }
}

private fun leaveEditorTo(origin: TawaRoute.EditorOrigin): TawaRoute = when (origin) {
    TawaRoute.EditorOrigin.PracticeList -> TawaRoute.PracticeList
    TawaRoute.EditorOrigin.Mantras -> TawaRoute.Main(MainScreen.MANTRAS)
    TawaRoute.EditorOrigin.Today -> TODAY
}

/**
 * Goes to Today, on the present day, at each new [signal]. Its own composable, so that [TodayViewModel] is only created
 * once a tap has happened.
 */
@Composable
private fun OpenTodayEffect(signal: Int, onLandOnToday: () -> Unit) {
    val todayViewModel: TodayViewModel = tawaViewModel()
    LaunchedEffect(signal) {
        onLandOnToday()
        todayViewModel.showToday()
    }
}

class FirstRunGateViewModel @Inject constructor(
    private val settingsStore: ReminderSettingsStore,
    private val dates: CurrentDateSource,
    defaultPractice: DefaultPractice,
) : ViewModel() {
    init {
        viewModelScope.launch { defaultPractice.addOnce() }
    }

    /** `null` until the settings are read. */
    val startupState: StateFlow<StartupState?> =
        combine(settingsStore.onboardingDone, settingsStore.lastScreen, ::StartupState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The app came to the front: it may have been away over midnight. */
    fun refreshDate() = dates.refresh()

    /** About is not a screen to open the app on. */
    fun remember(screen: MainScreen) {
        if (screen == MainScreen.ABOUT) return
        viewModelScope.launch { settingsStore.setLastScreen(screen) }
    }
}

data class StartupState(val onboardingDone: Boolean, val lastScreen: MainScreen)

/**
 * The whole app but its theme: the first pages, then the screens. [openToday]: the app was started from a
 * notification, so it does not open on the last screen; it goes to Today at each new [resetToTodaySignal] too, and to
 * the timer at each new [openTimerSignal].
 */
@Composable
fun TawaApp(
    settings: AppSettings,
    openToday: Boolean = false,
    resetToTodaySignal: Int = 0,
    openTimerSignal: Int = 0,
    viewModel: FirstRunGateViewModel = tawaViewModel(),
) {
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }
    val startupState by viewModel.startupState.collectAsState()
    val firstRoute by rememberSaveable { mutableStateOf<TawaRoute?>(if (openToday) TODAY else null) }
    when (val state = startupState) {
        // Nothing to draw yet: the window background already has the right colour.
        null -> Unit
        else -> if (state.onboardingDone) {
            TawaNavigation(
                settings = settings,
                startRoute = firstRoute ?: TawaRoute.Main(state.lastScreen),
                onScreen = viewModel::remember,
                resetToTodaySignal = resetToTodaySignal,
                openTimerSignal = openTimerSignal,
            )
        } else {
            OnboardingRoute()
        }
    }
}
