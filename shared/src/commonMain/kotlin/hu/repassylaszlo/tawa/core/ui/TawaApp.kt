package hu.repassylaszlo.tawa.core.ui

import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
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
import hu.repassylaszlo.tawa.core.ui.component.SettingsPage
import hu.repassylaszlo.tawa.core.ui.platform.tawaViewModel
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.onboarding.OnboardingRoute
import hu.repassylaszlo.tawa.portability.ExportRoute
import hu.repassylaszlo.tawa.practice.DefaultPractice
import hu.repassylaszlo.tawa.practice.PracticeEditorRoute
import hu.repassylaszlo.tawa.practice.PracticeListRoute
import hu.repassylaszlo.tawa.practice.PresetsRoute
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SettingsLinks
import hu.repassylaszlo.tawa.reminding.SittingQuestion
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.TimerRoute
import hu.repassylaszlo.tawa.tracking.MantrasRoute
import hu.repassylaszlo.tawa.tracking.StatisticsRoute
import hu.repassylaszlo.tawa.tracking.TodayRoute
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.LookForUpdates
import hu.repassylaszlo.tawa.update.UpdateNotice
import hu.repassylaszlo.tawa.update.UpdateViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val TODAY = TawaRoute.Main(MainScreen.REMINDERS)

private sealed interface TawaRoute : java.io.Serializable {
    /** One of the screens in the menu. */
    data class Main(val screen: MainScreen) : TawaRoute

    data object PracticeList : TawaRoute

    /**
     * The preset picker after the first start; [origin] is Reminders, or that of the add-practice editor it was
     * opened from.
     */
    data class Presets(val origin: EditorOrigin) : TawaRoute

    enum class EditorOrigin { PracticeList, Today, Mantras, Reminders }

    data class PracticeEditor(val practiceId: Long?, val origin: EditorOrigin = EditorOrigin.PracticeList) : TawaRoute

    /** The settings behind the three dots of a screen, or behind a row of Settings; [from] is where they opened. */
    data class SittingSettings(val from: MainScreen) : TawaRoute

    data object ReminderSettings : TawaRoute

    /** Opened from Statistics or from Settings, and returns there. */
    data class Export(val from: MainScreen) : TawaRoute
}

/**
 * The settings, which each system has its own of: the Settings [screen], those of the [sittings], and those of the
 * [reminders], `null` where there are none.
 */
class AppSettings(
    val screen: @Composable (SettingsLinks) -> Unit,
    val sittings: @Composable () -> Unit,
    val reminders: (@Composable () -> Unit)? = null,
)

/**
 * One opening of the app; each is a new object. [showsMenu]: the user opened it to look around, so the menu is open
 * over the screen, to show where to go from there. Not when the app was opened for one thing, such as a reminder.
 */
class AppOpening(val showsMenu: Boolean)

/** [TawaRoute.PracticeList] is opened from Today and returns to it. [onScreen] gets each main screen shown. */
@Composable
@Suppress("LongParameterList")
private fun TawaNavigation(
    startRoute: TawaRoute,
    settings: AppSettings,
    opening: AppOpening,
    onScreen: (MainScreen) -> Unit,
    resetToTodaySignal: Int = 0,
    openTimerSignal: Int = 0,
) {
    var route by rememberSaveable { mutableStateOf(startRoute) }
    val sittingViewModel: SittingViewModel = tawaViewModel()
    val menu = rememberMenuState(opening, sittingViewModel, isOnMainScreen = { route is TawaRoute.Main })
    if (resetToTodaySignal > 0) OpenTodayEffect(resetToTodaySignal, menu) { route = TODAY }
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
    when (val current = route) {
        is TawaRoute.Main -> {
            LaunchedEffect(current.screen) {
                if (!(onReminderSitting && current.screen == MainScreen.TIMER)) onScreen(current.screen)
            }
            val select: (MainScreen) -> Unit = {
                onReminderSitting = false
                route = TawaRoute.Main(it)
            }
            MenuAndNotice(current.screen, menu, updateViewModel, select) {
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

        is TawaRoute.Presets -> PresetsRoute(
            onDone = { route = leaveEditorTo(current.origin) },
            onBack = { route = leavePresetsTo(current.origin) },
        )

        is TawaRoute.SittingSettings ->
            SittingSettingsRoute(settings, onBack = { route = TawaRoute.Main(current.from) })

        is TawaRoute.ReminderSettings -> ReminderSettingsRoute(settings, onBack = { route = TODAY })

        is TawaRoute.Export -> ExportRoute(onBack = { route = TawaRoute.Main(current.from) })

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

/**
 * The menu, open at each [opening] that shows it. Not during a sitting, whose timer is what the app is opened for, and
 * not over a page that has no menu: what was being edited waits there.
 */
@Composable
private fun rememberMenuState(
    opening: AppOpening,
    sittings: SittingViewModel,
    isOnMainScreen: () -> Boolean,
): DrawerState {
    fun atOpening(): DrawerValue {
        val isSitting = sittings.running.value != null || sittings.opening.value != null
        return if (opening.showsMenu && !isSitting && isOnMainScreen()) DrawerValue.Open else DrawerValue.Closed
    }
    // It is kept when Android makes the screen anew, as after a rotation: that is not another opening.
    val menu = rememberDrawerState(atOpening())
    val first = remember { opening }
    LaunchedEffect(opening) { if (opening !== first) menu.snapTo(atOpening()) }
    return menu
}

@Composable
private fun SittingSettingsRoute(settings: AppSettings, onBack: () -> Unit) =
    SettingsPage(stringResource(Str.sitting_settings), onBack, content = settings.sittings)

@Composable
private fun ReminderSettingsRoute(settings: AppSettings, onBack: () -> Unit) =
    SettingsPage(stringResource(Str.today_reminder_settings), onBack, content = settings.reminders ?: {})

@Composable
private fun MenuAndNotice(
    screen: MainScreen,
    menu: DrawerState,
    updates: UpdateViewModel,
    onSelect: (MainScreen) -> Unit,
    content: @Composable () -> Unit,
) = MainMenu(screen, onSelect = onSelect, state = menu) {
    // The timer stays quiet: someone may be sitting in front of it.
    val notice: @Composable () -> Unit = { if (screen != MainScreen.TIMER) UpdateNotice(updates) }
    CompositionLocalProvider(LocalNotice provides notice, content = content)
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
            onLeaveReminderSitting = { onSitting(false) },
            onOpenSettings = { onNavigate(TawaRoute.SittingSettings(from = screen)) },
        )

        MainScreen.MANTRAS -> MantrasRoute(
            onEdit = { onNavigate(TawaRoute.PracticeEditor(it, TawaRoute.EditorOrigin.Mantras)) },
        )

        MainScreen.STATISTICS -> StatisticsRoute(onOpenExport = { onNavigate(TawaRoute.Export(from = screen)) })

        MainScreen.SETTINGS -> settings.screen(
            SettingsLinks(
                onOpenSittings = { onNavigate(TawaRoute.SittingSettings(from = screen)) },
                onOpenExport = { onNavigate(TawaRoute.Export(from = screen)) },
            ),
        )

        MainScreen.ABOUT -> AboutScreen()

        MainScreen.REMINDERS -> TodayRoute(
            onManagePractices = { onNavigate(TawaRoute.PracticeList) },
            // The editor's exits follow `origin`, so it has to be Today.
            onAddPractice = {
                onNavigate(TawaRoute.PracticeEditor(practiceId = null, origin = TawaRoute.EditorOrigin.Today))
            },
            onOpenPresets = { onNavigate(TawaRoute.Presets(TawaRoute.EditorOrigin.Reminders)) },
            onOpenSettings = { onNavigate(TawaRoute.ReminderSettings) }.takeIf { settings.reminders != null },
            onStartSitting = { row, slot ->
                sittingViewModel.startSlot(row.practiceId, slot.slotId)
                onSitting(true)
            },
        )
    }
}

private fun leavePresetsTo(origin: TawaRoute.EditorOrigin): TawaRoute =
    if (origin == TawaRoute.EditorOrigin.Reminders) TODAY else TawaRoute.PracticeEditor(practiceId = null, origin)

private fun leaveEditorTo(origin: TawaRoute.EditorOrigin): TawaRoute = when (origin) {
    TawaRoute.EditorOrigin.PracticeList -> TawaRoute.PracticeList
    TawaRoute.EditorOrigin.Mantras -> TawaRoute.Main(MainScreen.MANTRAS)
    TawaRoute.EditorOrigin.Today,
    TawaRoute.EditorOrigin.Reminders,
    -> TODAY
}

/**
 * Goes to Today, on the present day and with the [menu] closed, at each new [signal]. Its own composable, so that
 * [TodayViewModel] is only created once a tap has happened.
 */
@Composable
private fun OpenTodayEffect(signal: Int, menu: DrawerState, onLandOnToday: () -> Unit) {
    val todayViewModel: TodayViewModel = tawaViewModel()
    LaunchedEffect(signal) {
        onLandOnToday()
        menu.snapTo(DrawerValue.Closed)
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
 * the timer at each new [openTimerSignal]. A new [opening] is for a window that was away while the app ran.
 */
@Composable
@Suppress("LongParameterList")
fun TawaApp(
    settings: AppSettings,
    openToday: Boolean = false,
    opening: AppOpening = remember { AppOpening(showsMenu = !openToday) },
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
                opening = opening,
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
