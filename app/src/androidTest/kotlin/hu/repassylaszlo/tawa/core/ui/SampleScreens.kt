package hu.repassylaszlo.tawa.core.ui

import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.time.elapsedMillis
import hu.repassylaszlo.tawa.core.ui.component.CardPage
import hu.repassylaszlo.tawa.core.ui.component.FactsCard
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.model.DailyGoal
import hu.repassylaszlo.tawa.domain.model.DayStatus
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.domain.model.ReminderSlot
import hu.repassylaszlo.tawa.onboarding.OnboardingPermissionsPage
import hu.repassylaszlo.tawa.onboarding.OnboardingScaffold
import hu.repassylaszlo.tawa.portability.ExportRange
import hu.repassylaszlo.tawa.portability.MarkdownExportActions
import hu.repassylaszlo.tawa.portability.MarkdownExportDialog
import hu.repassylaszlo.tawa.practice.PracticeEditorActions
import hu.repassylaszlo.tawa.practice.PracticeEditorScreen
import hu.repassylaszlo.tawa.practice.PracticeEditorUiState
import hu.repassylaszlo.tawa.practice.PracticeListActions
import hu.repassylaszlo.tawa.practice.PracticeListItem
import hu.repassylaszlo.tawa.practice.PracticeListScreen
import hu.repassylaszlo.tawa.practice.PracticeListUiState
import hu.repassylaszlo.tawa.practice.PracticeOrderList
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PracticeTemplatesDialog
import hu.repassylaszlo.tawa.reminding.DoNotDisturbSetting
import hu.repassylaszlo.tawa.reminding.GeneralSectionContent
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.SettingsScreen
import hu.repassylaszlo.tawa.reminding.SignalSettings
import hu.repassylaszlo.tawa.reminding.Sitting
import hu.repassylaszlo.tawa.reminding.TimerActions
import hu.repassylaszlo.tawa.reminding.TimerScreen
import hu.repassylaszlo.tawa.reminding.TimerSetupCard
import hu.repassylaszlo.tawa.reminding.WithSittingSettings
import hu.repassylaszlo.tawa.reminding.setupKey
import hu.repassylaszlo.tawa.tracking.ChangeMalasDialog
import hu.repassylaszlo.tawa.tracking.DoneSitting
import hu.repassylaszlo.tawa.tracking.MantraCounterCard
import hu.repassylaszlo.tawa.tracking.MantraCounterScreen
import hu.repassylaszlo.tawa.tracking.MantraDay
import hu.repassylaszlo.tawa.tracking.MantraStats
import hu.repassylaszlo.tawa.tracking.MantraTodayCard
import hu.repassylaszlo.tawa.tracking.PracticeDay
import hu.repassylaszlo.tawa.tracking.PracticeOfDay
import hu.repassylaszlo.tawa.tracking.StatisticsScreen
import hu.repassylaszlo.tawa.tracking.TodayPracticeRow
import hu.repassylaszlo.tawa.tracking.TodayScreen
import hu.repassylaszlo.tawa.tracking.TodaySlot
import hu.repassylaszlo.tawa.tracking.TodayUiState
import hu.repassylaszlo.tawa.tracking.countTotalSentence
import hu.repassylaszlo.tawa.tracking.malasTodaySentence
import hu.repassylaszlo.tawa.tracking.minuteReached
import hu.repassylaszlo.tawa.tracking.orderTodayRows
import hu.repassylaszlo.tawa.update.AutomaticUpdateRow
import hu.repassylaszlo.tawa.update.UpdateCheckRow
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

/** The app's screens with sample content, for the render and layout tests. */
internal object SampleScreens {
    private val today = LocalDate(2026, 9, 10)

    /**
     * An afternoon: a sitting practice opened to its times (answered, due, later), a mantra practice for the
     * evening, one already done and one that is only done or not. [banners] adds the two permission warnings.
     */
    @Composable
    fun Reminders(banners: Boolean = false) {
        val zone = TimeZone.of("Europe/Budapest")
        val rows = listOf(
            row(
                1, PracticePreset.TAWA, DayStatus.PARTIAL, DailyGoal(target = 3), done = 2,
                slots = listOf(slot(1, 6, 0, true), slot(2, 7, 25, true), slot(3, 16, 0), slot(4, 20, 0)),
            ),
            row(
                2, PracticePreset.AVALOKITESHVARA, DayStatus.PENDING, DailyGoal(target = 3, type = PracticeType.COUNT),
                done = 0, slots = listOf(slot(5, 20, 30)),
            ),
            row(
                3, PracticePreset.OTHER_MANTRA, DayStatus.ALL_COMPLETED, DailyGoal(type = PracticeType.COUNT),
                done = 1, slots = listOf(slot(6, 7, 0, true)),
            ),
            row(
                4, PracticePreset.MOVEMENT, DayStatus.PENDING, DailyGoal(type = PracticeType.UNTIMED),
                done = 0, slots = listOf(TodaySlot(null, null, EntryStatus.UNKNOWN, occurrenceId = null)),
            ),
        )
        val now = today.atTime(16, 5).toInstant(zone)
        InNavigation(MainScreen.REMINDERS) {
            TodayScreen(
                state = TodayUiState(
                    rows = orderTodayRows(rows, today, zone, now),
                    expandedPracticeIds = setOf(1),
                    date = today,
                    minuteNow = minuteReached(today, now, zone),
                    canScheduleExactAlarms = !banners,
                    notificationPermission = if (banners) {
                        NotificationPermissionDecision.SHOULD_REQUEST
                    } else {
                        NotificationPermissionDecision.GRANTED
                    },
                ),
                onToggleExpanded = {},
                onAnswer = { _, _, _ -> },
            )
        }
    }

    @Composable
    @Suppress("LongParameterList") // One for each thing the row shows.
    private fun row(
        id: Long,
        preset: PracticePreset,
        dayStatus: DayStatus,
        goal: DailyGoal,
        done: Int,
        slots: List<TodaySlot>,
    ) = TodayPracticeRow(
        practiceId = id,
        practiceName = stringResource(preset.practice.nameRes.id),
        dayStatus = dayStatus,
        colorArgb = preset.practice.color.argb,
        slots = slots,
        goal = goal,
        done = done,
    )

    private fun slot(id: Long, hour: Int, minute: Int, done: Boolean = false) = TodaySlot(
        slotId = id,
        minuteOfDay = hour * 60 + minute,
        status = if (done) EntryStatus.COMPLETED else EntryStatus.UNKNOWN,
        occurrenceId = null,
    )

    @Composable
    fun Timer() = InNavigation(MainScreen.PRACTICES) {
        WithSittingSettings {
            CardPage {
                TimerSetupCard(
                    setupKey = PracticePreset.TAWA.practice.toPractice("Gompa", Instant.fromEpochSeconds(0)).setupKey,
                    minutes = 5,
                    signal = SignalSettings({ stringResource(R.string.settings_on) }, {}, DoNotDisturbSetting({ false }, {})),
                    onMinutes = {},
                    onBegin = {},
                )
                FactsCard(
                    listOf(
                        stringResource(R.string.practice_week) to pluralStringResource(R.plurals.practice_times, 9, 9),
                        stringResource(R.string.menu_reminders) to "6:00, 16:00, 20:00",
                    ),
                )
            }
        }
    }

    /** Two thirds of a long sitting are left. */
    @Composable
    fun RunningTimer() {
        val running = remember {
            Sitting(elapsedMillis() + 60 * 60_000, boot = 0, minutes = 90, date = "$today", startMinute = 800, name = "Gompa")
        }
        TimerScreen(running, null, TimerActions())
    }

    @Composable
    fun Statistics() = InNavigation(MainScreen.STATISTICS) {
        StatisticsScreen(
            today = today,
            days = listOf(
                PracticeDay(
                    today,
                    listOf(
                        done(1, PracticePreset.TAWA, listOf(DoneSitting(360, false, 5), DoneSitting(445, false, 5))),
                        done(3, PracticePreset.OTHER_MANTRA, malas = 1),
                        done(4, PracticePreset.MOVEMENT, listOf(DoneSitting(null, false, null))),
                    ),
                ),
                PracticeDay(
                    today.minusDays(1),
                    listOf(
                        done(
                            1, PracticePreset.TAWA,
                            listOf(DoneSitting(360, false, 5), DoneSitting(960, false, 10), DoneSitting(null, true, 15)),
                        ),
                        done(2, PracticePreset.AVALOKITESHVARA, malas = 3),
                    ),
                ),
                // A "Yes" without the timer has no known length.
                PracticeDay(
                    today.minusDays(2),
                    listOf(
                        done(1, PracticePreset.TAWA, listOf(DoneSitting(445, false, null), DoneSitting(1200, false, 10))),
                        done(2, PracticePreset.AVALOKITESHVARA, malas = 2),
                    ),
                ),
            ) + listOf(15, 20, 0, 10, 25, 15, 5, 20, 30, 0, 10).mapIndexedNotNull { index, minutes ->
                // Enough earlier days for the chart.
                val sat = done(1, PracticePreset.TAWA, listOf(DoneSitting(360, false, minutes)))
                PracticeDay(today.minusDays(index + 3L), listOf(sat)).takeIf { minutes > 0 }
            },
        )
    }

    private val mantras
        @Composable get() = listOf(
            stats(2, PracticePreset.AVALOKITESHVARA, 1240, 3, 1, 0, 4, 2, 3, 0).copy(mantraGoal = 600_000),
            stats(3, PracticePreset.OTHER_MANTRA, 18, 0, 1, 1, 0, 0, 0, 1).copy(looseMantras = 45, todayExtras = 1),
        )

    @Composable
    fun MantraPage() = InNavigation(MainScreen.PRACTICES) {
        val mantra = mantras.first()
        CardPage {
            MantraTodayCard(onAddMala = {}, onChangeMalas = {})
            MantraCounterCard(mantra) {}
            FactsCard(
                listOf(
                    null to "${malasTodaySentence(mantra.today, 3)} ${countTotalSentence(mantra.mantras, 600_000)}",
                    stringResource(R.string.menu_reminders) to stringResource(R.string.practice_no_reminder),
                ),
            )
        }
    }

    @Composable
    fun MantraCounter() =
        MantraCounterScreen(mantras.last(), onCount = {}, onBack = {})

    @Composable
    fun PracticeOrder() = InNavigation(MainScreen.PRACTICES) {
        val presets = listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA, PracticePreset.OTHER_MANTRA)
        PracticeOrderList(presets.mapIndexed { index, preset -> practice(index + 1L, preset) }, onArrange = {})
    }

    @Composable
    private fun practice(id: Long, preset: PracticePreset) =
        preset.practice.toPractice(stringResource(preset.practice.nameRes.id), Instant.fromEpochSeconds(0)).copy(id = id)

    @Composable
    fun ChangeMalas() = ChangeMalasDialog(mantras.first(), onConfirm = { _, _ -> }, onDismiss = {})

    @Composable
    private fun done(id: Long, preset: PracticePreset, sittings: List<DoneSitting> = emptyList(), malas: Int = 0) =
        PracticeOfDay(
            practiceId = id,
            name = stringResource(preset.practice.nameRes.id),
            colorArgb = preset.practice.color.argb,
            type = preset.practice.type,
            sittings = sittings,
            malas = malas,
        )

    @Composable
    private fun stats(id: Long, preset: PracticePreset, total: Int, vararg malas: Int) = MantraStats(
        practiceId = id,
        name = stringResource(preset.practice.nameRes.id),
        colorArgb = preset.practice.color.argb,
        total = total,
        days = malas.mapIndexed { index, count -> MantraDay(today.minusDays(malas.size - 1L - index), count) },
    )

    @Composable
    fun Settings(language: AppLanguage) = InNavigation(MainScreen.SETTINGS) {
        SettingsScreen(
            general = {
                Column {
                    GeneralSectionContent(language, onSelectLanguage = {})
                    UpdateCheckRow(isOn = true, onSwitch = {})
                    AutomaticUpdateRow(isOn = true, isAllowed = true, onSwitch = {})
                }
            },
        )
    }

    @Composable
    fun About() = InNavigation(MainScreen.ABOUT) { AboutScreen(version = "$today", builtFrom = "main@8c88871") }

    @Composable
    fun More() = InNavigation(null) { MoreScreen(hasSync = true, onSelect = {}) }

    @Composable
    private fun InNavigation(screen: MainScreen?, content: @Composable () -> Unit) =
        MainNavigation(screen, onSelect = {}, onMore = {}) {
            val back = {}.takeIf { screen?.isUnderMore == true }
            CompositionLocalProvider(LocalBackToMore provides back, content = content)
        }

    @Composable
    fun Export() = MarkdownExportDialog(
        range = ExportRange(LocalDate(today.year, today.month, 1), today),
        today = today,
        onRange = {},
        actions = MarkdownExportActions(onSave = {}, onShare = {}, onDismiss = {}),
    )

    /** [untouchedNew]: a new practice, with the button of the templates. */
    @Composable
    fun Editor(untouchedNew: Boolean = false) = PracticeEditorScreen(
        state = PracticeEditorUiState(
            practiceId = if (untouchedNew) null else 1,
            name = if (untouchedNew) "" else "Gompa",
            colorArgb = PracticeColor.SAGE.argb,
            slots = listOf(
                ReminderSlot(id = 1, practiceId = 1, minuteOfDay = 6 * 60, enabled = true),
                ReminderSlot(id = 2, practiceId = 1, minuteOfDay = 9 * 60 + 30, enabled = true),
            ),
        ),
        actions = PracticeEditorActions(
            onNameChange = {},
            onColorChange = {},
            onNotesChange = {},
            onSave = {},
        ),
        onSlotAction = {},
    )

    @Composable
    fun MantraEditor() = PracticeEditorScreen(
        state = PracticeEditorUiState(
            practiceId = 1,
            name = "Vajrasattva",
            practiceType = PracticeType.COUNT,
            earlierMalas = 50_000,
        ),
        actions = PracticeEditorActions(onNameChange = {}, onColorChange = {}, onNotesChange = {}, onSave = {}),
        onSlotAction = {},
    )

    @Composable
    fun Practices() = InNavigation(MainScreen.PRACTICES) {
        val presets = listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA, PracticePreset.MOVEMENT)
        PracticeListScreen(
            state = PracticeListUiState(
                items = presets.mapIndexed { index, preset -> PracticeListItem(practice(index + 1L, preset), emptyList()) },
                isLoaded = true,
            ),
            actions = PracticeListActions(),
            rows = mapOf(
                2L to row(
                    2, PracticePreset.AVALOKITESHVARA, DayStatus.ALL_COMPLETED, DailyGoal(type = PracticeType.COUNT),
                    done = 1, slots = listOf(slot(1, 7, 0, true)),
                ),
            ),
        )
    }

    @Composable
    fun Templates() = PracticeTemplatesDialog(onChoose = { _, _ -> }, onDismiss = {})

    @Composable
    fun OnboardingPermissions() {
        OnboardingScaffold(onFinish = {}) {
            OnboardingPermissionsPage(
                permission = NotificationPermissionDecision.SHOULD_REQUEST,
                canScheduleExactAlarms = false,
                onPermissionRequested = {},
            )
        }
    }
}

/** What `attachBaseContext` does for a real Activity. The wrapper keeps the Activity findable. */
@Composable
internal fun InHungarian(content: @Composable () -> Unit) {
    val activity = LocalContext.current
    val hungarian = remember(activity) { activity.localized(AppLanguage.HUNGARIAN).resources }
    val context = remember(activity) {
        object : ContextWrapper(activity) {
            override fun getResources() = hungarian
        }
    }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalResources provides hungarian,
        LocalConfiguration provides hungarian.configuration,
        content = content,
    )
}
