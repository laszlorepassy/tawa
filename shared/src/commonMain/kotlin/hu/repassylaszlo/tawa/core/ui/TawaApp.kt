package hu.repassylaszlo.tawa.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.core.ui.component.PageWidth
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.platform.Storable
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.farewell.Farewell
import hu.repassylaszlo.tawa.farewell.FarewellRoute
import hu.repassylaszlo.tawa.onboarding.OnboardingRoute
import hu.repassylaszlo.tawa.onboarding.StartScreen
import hu.repassylaszlo.tawa.portability.BackupRoute
import hu.repassylaszlo.tawa.practice.PracticeEditorRoute
import hu.repassylaszlo.tawa.practice.PracticeListRoute
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import hu.repassylaszlo.tawa.practice.PracticePageExits
import hu.repassylaszlo.tawa.practice.PracticePageRoute
import hu.repassylaszlo.tawa.practice.PracticeRemoval
import hu.repassylaszlo.tawa.reminding.FreeTimerPage
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.SittingQuestion
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerRoute
import hu.repassylaszlo.tawa.sync.SyncScreen
import hu.repassylaszlo.tawa.sync.SyncViewModel
import hu.repassylaszlo.tawa.tracking.ReminderControls
import hu.repassylaszlo.tawa.tracking.StatisticsRoute
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.LookForUpdates
import hu.repassylaszlo.tawa.update.UpdateNotice
import hu.repassylaszlo.tawa.update.UpdateNowRow
import hu.repassylaszlo.tawa.update.UpdateViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val TODAY = TawaRoute.Main(MainScreen.REMINDERS)
private val HOME = TawaRoute.Main(MainScreen.PRACTICES)

private sealed interface TawaRoute : Storable {
    data class Main(val screen: MainScreen) : TawaRoute

    /** The page that leads to the main screens under it. */
    data object More : TawaRoute

    /** What the app begins with while there is no practice. */
    data object Start : TawaRoute

    /** The sync page, with the field for the code of the other device already open. */
    data object JoinSync : TawaRoute

    /** The page of a practice. It returns to [from], the list it was opened from. */
    data class Practice(val practiceId: Long, val from: TawaRoute = HOME) : TawaRoute

    /** The timer that belongs to no practice. */
    data object FreeTimer : TawaRoute

    /** A new practice without an id. It returns to [from]. With [addsReminder] it opens at a new reminder time. */
    data class PracticeEditor(
        val practiceId: Long?,
        val from: TawaRoute = HOME,
        val addsReminder: Boolean = false,
    ) : TawaRoute
}

/**
 * The settings, which each system has its own of: the Settings [screen], the [signal] of the sittings, and
 * those of the [reminders], `null` where there are none; and the row that scans the code of another device, where
 * there is a camera. The [farewell] of the last native version, `null` where there is none.
 */
class AppSettings(
    val screen: @Composable () -> Unit,
    val signal: SignalSettings,
    val reminders: ReminderControls? = null,
    val scanSyncCode: @Composable (onCode: (String) -> Unit) -> Unit = {},
    val farewell: Farewell? = null,
)

/**
 * A sitting covers whatever is shown, and when it is closed that is there again. The [farewell] comes before the
 * screens, until it is put off; a reminder that was tapped is never covered by it.
 */
@Composable
private fun TawaNavigation(
    startRoute: TawaRoute,
    settings: AppSettings,
    openToday: Boolean = false,
    resetToTodaySignal: Int = 0,
    openTimerSignal: Int = 0,
) {
    var route by rememberSaveable { mutableStateOf(startRoute) }
    var isFarewellPutOff by rememberSaveable { mutableStateOf(openToday) }
    val sittingViewModel: SittingViewModel = tawaViewModel()
    if (resetToTodaySignal > 0) {
        OpenTodayEffect(resetToTodaySignal) {
            route = TODAY
            isFarewellPutOff = true
            sittingViewModel.closeOutcome()
        }
    }
    // The sitting of a reminder: it is there by itself, and after it come the reminders.
    LaunchedEffect(openTimerSignal) {
        if (openTimerSignal > 0) {
            route = TODAY
            isFarewellPutOff = true
        }
    }
    SittingQuestion(sittingViewModel)
    val updateViewModel: UpdateViewModel = tawaViewModel()
    LookForUpdates(updateViewModel)
    val canJoin = tawaViewModel<SyncViewModel>().isAvailable
    BeginWhenEmpty(isHome = route == HOME) {
        route = if (canJoin) TawaRoute.Start else TawaRoute.PracticeEditor(practiceId = null)
    }
    val farewell = settings.farewell
    if (isInSitting(sittingViewModel)) {
        TimerRoute(sittingViewModel)
    } else if (farewell != null && !isFarewellPutOff) {
        PageWidth { FarewellRoute(farewell, onLater = { isFarewellPutOff = true }) }
    } else {
        RouteContent(route, sittingViewModel, updateViewModel, settings, onRoute = { route = it })
    }
}

@Composable
private fun RouteContent(
    route: TawaRoute,
    sittings: SittingViewModel,
    updates: UpdateViewModel,
    settings: AppSettings,
    onRoute: (TawaRoute) -> Unit,
) {
    when (route) {
        is TawaRoute.Main -> NavigationAndNotice(route.screen, updates, onRoute) {
            MainRoute(route.screen, settings, updates, onRoute)
        }

        is TawaRoute.More -> NavigationAndNotice(null, updates, onRoute) {
            MoreScreen(
                hasSync = tawaViewModel<SyncViewModel>().isAvailable,
                onSelect = { onRoute(TawaRoute.Main(it)) },
            )
        }

        is TawaRoute.Start -> PageWidth {
            val gate: FirstRunGateViewModel = tawaViewModel()
            StartScreen(
                onCreate = { onRoute(TawaRoute.PracticeEditor(practiceId = null)) },
                onLater = {
                    gate.putStartOff()
                    onRoute(HOME)
                },
                onJoin = { onRoute(TawaRoute.JoinSync) },
                onRestore = { onRoute(TawaRoute.Main(MainScreen.BACKUP)) },
                onBack = { onRoute(HOME) },
            )
        }

        is TawaRoute.JoinSync -> NavigationAndNotice(MainScreen.SYNC, updates, onRoute) {
            SyncScreen(settings.scanSyncCode, entersCode = true)
        }

        is TawaRoute.Practice -> NavigationAndNotice(MainScreen.PRACTICES, updates, onRoute, swipes = false) {
            val exits = PracticePageExits(
                onBack = { onRoute(route.from) },
                onEdit = { onRoute(TawaRoute.PracticeEditor(route.practiceId, from = route)) },
            )
            PracticePageRoute(route.practiceId, sittings, settings.signal, exits)
        }

        is TawaRoute.FreeTimer -> NavigationAndNotice(MainScreen.PRACTICES, updates, onRoute, swipes = false) {
            FreeTimerPage(sittings, settings.signal, onBack = { onRoute(HOME) })
        }

        is TawaRoute.PracticeEditor -> PageWidth { EditorPage(route, onRoute) }
    }
}

/** After a new practice comes its page. */
@Composable
private fun EditorPage(route: TawaRoute.PracticeEditor, onRoute: (TawaRoute) -> Unit) {
    val leave = { onRoute(route.from) }
    PracticeEditorRoute(
        practiceId = route.practiceId,
        addsReminder = route.addsReminder,
        onDone = { id -> if (route.practiceId == null) onRoute(TawaRoute.Practice(id)) else leave() },
        onBack = leave,
        removal = { isDirty ->
            route.practiceId?.let { PracticeRemoval(it, isDirty, onGone = { onRoute(HOME) }) }
        },
    )
}

/**
 * Without a practice the app begins with adding one. Only once: whoever leaves that, or has archived the last one, is
 * shown the empty list; and never again after "Later".
 */
@Composable
private fun BeginWhenEmpty(isHome: Boolean, gate: FirstRunGateViewModel = tawaViewModel(), onOpen: () -> Unit) {
    var isDecided by rememberSaveable { mutableStateOf(false) }
    if (isDecided || !isHome) return
    val list by tawaViewModel<PracticeListViewModel>().uiState.collectAsState()
    val isPutOff by gate.startPutOff.collectAsState()
    LaunchedEffect(list.isLoaded, isPutOff) {
        if (!list.isLoaded || isPutOff == null) return@LaunchedEffect
        isDecided = true
        if (list.active.isEmpty() && isPutOff == false) onOpen()
    }
}

/**
 * [screen]: `null` on the page "More". [swipes]: whether a sideways swipe turns the page of the bar; off where the page
 * is a screen of the bar only in the navigation, such as a practice or the free timer.
 */
@Composable
private fun NavigationAndNotice(
    screen: MainScreen?,
    updates: UpdateViewModel,
    onRoute: (TawaRoute) -> Unit,
    swipes: Boolean = true,
    content: @Composable () -> Unit,
) {
    val onMore = { onRoute(TawaRoute.More) }
    val isUnderMore = screen?.isUnderMore == true
    // Before the content, whose own handlers come first.
    BackHandler(enabled = isUnderMore, onBack = onMore)
    MainNavigation(screen, onSelect = { onRoute(TawaRoute.Main(it)) }, onMore, swipes = swipes) {
        val notice: @Composable () -> Unit = { UpdateNotice(updates) }
        CompositionLocalProvider(
            LocalNotice provides notice,
            LocalBackToMore provides onMore.takeIf { isUnderMore },
        ) {
            PageWidth(content)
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
    settings: AppSettings,
    updates: UpdateViewModel,
    onRoute: (TawaRoute) -> Unit,
) {
    when (screen) {
        MainScreen.PRACTICES -> PracticeListRoute(
            onOpen = { onRoute(TawaRoute.Practice(it)) },
            onCreate = { onRoute(TawaRoute.PracticeEditor(practiceId = null)) },
            onOpenFree = { onRoute(TawaRoute.FreeTimer) },
        )

        MainScreen.REMINDERS -> TodayRoute(
            reminders = settings.reminders,
            onOpenPractice = { onRoute(TawaRoute.Practice(it, from = TODAY)) },
            onAddReminder = { onRoute(TawaRoute.PracticeEditor(it, from = TODAY, addsReminder = true)) },
        )

        MainScreen.STATISTICS -> StatisticsRoute()

        MainScreen.BACKUP -> BackupRoute()

        MainScreen.SYNC -> SyncScreen(settings.scanSyncCode)

        MainScreen.SETTINGS -> settings.screen()

        MainScreen.ABOUT -> AboutScreen { UpdateNowRow(updates) }
    }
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

class FirstRunGateViewModel(
    private val settingsStore: ReminderSettingsStore,
    private val dates: CurrentDateSource,
) : ViewModel() {
    /** `null` until the settings are read. */
    val onboardingDone: StateFlow<Boolean?> =
        settingsStore.onboardingDone.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** `true` until the settings are read. */
    val counterHintSeen: StateFlow<Boolean> by lazy {
        settingsStore.counterHintSeen.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    }

    fun hideCounterHint() {
        viewModelScope.launch { settingsStore.setCounterHintSeen() }
    }

    /** `null` until the settings are read. */
    val startPutOff: StateFlow<Boolean?> by lazy {
        settingsStore.startPutOff.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    fun putStartOff() {
        viewModelScope.launch { settingsStore.setStartPutOff() }
    }

    /** The app came to the front: it may have been away over midnight. */
    fun refreshDate() = dates.refresh()
}

/**
 * The whole app but its theme: the first pages, then the screens. [openToday]: the app was started from a
 * notification, so it opens on the reminders; it goes there at each new [resetToTodaySignal] too, and at each new
 * [openTimerSignal], for a sitting that is already running.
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
    val onboardingDone by viewModel.onboardingDone.collectAsState()
    when (onboardingDone) {
        // Nothing to draw yet: the window background already has the right colour.
        null -> Unit
        true -> TawaNavigation(
            startRoute = if (openToday) TODAY else HOME,
            settings = settings,
            openToday = openToday,
            resetToTodaySignal = resetToTodaySignal,
            openTimerSignal = openTimerSignal,
        )
        false -> OnboardingRoute()
    }
}
