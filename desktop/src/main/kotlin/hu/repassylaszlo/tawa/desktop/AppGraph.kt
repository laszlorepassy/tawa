package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.open
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.FirstRunGateViewModel
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.onboarding.OnboardingViewModel
import hu.repassylaszlo.tawa.portability.BackupExporter
import hu.repassylaszlo.tawa.portability.BackupImporter
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExportViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExporter
import hu.repassylaszlo.tawa.portability.PortabilityDaos
import hu.repassylaszlo.tawa.practice.PracticeDaos
import hu.repassylaszlo.tawa.practice.PracticeEditorViewModel
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.practice.PresetsViewModel
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.scheduling.SchedulingDaos
import hu.repassylaszlo.tawa.sync.PairingStore
import hu.repassylaszlo.tawa.sync.RELAY_URL
import hu.repassylaszlo.tawa.sync.Relay
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.sync.Sync
import hu.repassylaszlo.tawa.sync.SyncDaos
import hu.repassylaszlo.tawa.sync.SyncReminders
import hu.repassylaszlo.tawa.sync.SyncTables
import hu.repassylaszlo.tawa.sync.SyncViewModel
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.MantraCounter
import hu.repassylaszlo.tawa.tracking.MantraWriters
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.StatisticsViewModel
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.UpdateViewModel
import hu.repassylaszlo.tawa.update.Updates
import kotlin.reflect.KClass
import kotlin.reflect.cast
import kotlinx.coroutines.CoroutineScope

/** Everything the app is made of, one of each: what Hilt does on Android. */
class AppGraph(
    folder: DataFolder,
    scope: CoroutineScope,
    timeProvider: TimeProvider = SystemTimeProvider(),
    keepAwake: () -> Unit = ::keepAwake,
    relay: RelayAddress = RelayAddress(RELAY_URL),
    release: LatestRelease = GitHubRelease(),
) : ViewModelProvider.Factory {
    internal val database = AppDatabase.open(folder.resolve(AppDatabase.DATABASE_NAME))
    private val dataStore = PreferenceDataStoreFactory.create { folder.resolve("settings.preferences_pb") }
    private val gong = Gong(scope)
    private val dates = SelfReschedulingCurrentDateSource(timeProvider)
    private val access = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }

    val settings = DesktopSettings(dataStore, scope)
    val texts = DesktopTextSource(settings)
    val autostart = Autostart(folder)
    val notices = PopupNotices { if (settings.choices.value.reminderGong) gong.play() }

    private val alarms = LoopAlarms(notices)
    private val schedulingDaos =
        SchedulingDaos(database.practiceDao(), database.reminderSlotDao(), database.reminderOccurrenceDao())
    private val portabilityDaos = PortabilityDaos(
        database.practiceDao(), database.reminderSlotDao(), database.entryDao(), database.reminderOccurrenceDao(),
    )
    private val practiceDaos = PracticeDaos(
        database.practiceDao(), database.reminderSlotDao(), database.entryDao(), database.reminderOccurrenceDao(),
    )
    private val planner =
        OccurrencePlanner(schedulingDaos, database.entryDao(), alarms, timeProvider, RESOLVE_DEADLINE_HOURS)
    internal val repository = PracticeRepository(practiceDaos, database, planner, timeProvider, alarms)
    internal val entryWriter = EntryWriter(
        database, database.entryDao(), database.reminderOccurrenceDao(), alarms, notices, timeProvider,
    )
    internal val counter = MantraCounter(database, database.mantraDao(), database.entryDao())
    internal val exporter = BackupExporter(portabilityDaos, timeProvider)
    internal val importer = BackupImporter(portabilityDaos, database, alarms, planner)
    internal val presetCreator =
        PresetCreator(repository, database.practiceDao(), database, timeProvider, PresetNames(texts))
    private val reminderSettings = ReminderSettingsStore(dataStore)

    internal val sittingStore = SittingStore(FileSittingDisk(folder))
    private val recorder = SittingRecorder(
        sittingStore, repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter,
    )
    private val signals = DesktopSittingSignals(gong, scope, keepAwake) { settings.choices.value.sittingGong }
    private val timer = SittingTimer(signals, sittingStore, SittingSettingsStore(dataStore), timeProvider, recorder)

    val reminders = ReminderLoop(
        schedulingDaos,
        planner,
        OccurrenceResolver(schedulingDaos, alarms, RESOLVE_DEADLINE_HOURS),
        ReminderFireHandler(schedulingDaos, database.entryDao(), notices, timeProvider),
        notices,
        timeProvider,
        dates,
    )
    val answers = ReminderAnswers(schedulingDaos, entryWriter, timer, recorder)

    private val syncDaos = SyncDaos(
        database.syncDao(), database.practiceDao(), database.reminderSlotDao(), database.entryDao(),
        database.reminderOccurrenceDao(),
    )
    internal val syncTables = SyncTables(
        database, syncDaos, SyncReminders(alarms, notices, planner), timeProvider, PresetNames(texts),
    )
    val sync = Sync(Relay(relay), PairingStore(dataStore), syncTables, database)

    private val updates = Updates(dataStore, release, timeProvider)

    suspend fun followSittings() = timer.followToEnd()

    /** The app is closing: a sitting ends with it, and only its minutes so far are recorded. */
    suspend fun close() {
        timer.keepForRestart()
        recorder.settle()
        database.close()
    }

    /** The system is shutting down, so there is only time to put the sitting away. */
    fun keepSitting() = timer.keepForRestart()

    private val viewModels: Map<Class<*>, () -> ViewModel> = mapOf(
        FirstRunGateViewModel::class.java to { FirstRunGateViewModel(reminderSettings, dates) },
        OnboardingViewModel::class.java to { OnboardingViewModel(access, reminderSettings, alarms, presetCreator) },
        PresetsViewModel::class.java to { PresetsViewModel(presetCreator) },
        TodayViewModel::class.java to {
            TodayViewModel(
                repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter, alarms, access,
                reminderSettings, dates, presetCreator,
            )
        },
        PracticeListViewModel::class.java to {
            PracticeListViewModel(repository, database.entryDao(), LanguageLocale(texts))
        },
        PracticeEditorViewModel::class.java to { PracticeEditorViewModel(repository, timeProvider) },
        SittingViewModel::class.java to { SittingViewModel(sittingStore, timer, recorder, repository) },
        MantrasViewModel::class.java to {
            MantrasViewModel(database.mantraDao(), MantraWriters(counter, repository), dates, timeProvider)
        },
        StatisticsViewModel::class.java to { StatisticsViewModel(database.statisticsDao()) },
        SyncViewModel::class.java to { SyncViewModel(sync) },
        UpdateViewModel::class.java to { UpdateViewModel(updates) },
        DataPortabilityViewModel::class.java to {
            DataPortabilityViewModel(exporter, importer)
        },
        MarkdownExportViewModel::class.java to {
            val exporter = MarkdownExporter(repository, database.entryDao(), MarkdownTextsFactory(texts))
            MarkdownExportViewModel(exporter, timeProvider)
        },
    )

    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        val make = requireNotNull(viewModels[modelClass.java]) { "$modelClass is not in AppGraph" }
        return modelClass.cast(make())
    }
}
