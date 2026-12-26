package hu.repassylaszlo.tawa.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.data.open
import hu.repassylaszlo.tawa.core.di.RESOLVE_DEADLINE_HOURS
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.FirstRunGateViewModel
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.core.ui.platform.runningBuild
import hu.repassylaszlo.tawa.onboarding.OnboardingViewModel
import hu.repassylaszlo.tawa.portability.AutoBackup
import hu.repassylaszlo.tawa.portability.AutoBackupViewModel
import hu.repassylaszlo.tawa.portability.BackupExporter
import hu.repassylaszlo.tawa.portability.BackupImporter
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExportViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExporter
import hu.repassylaszlo.tawa.portability.SafetyCopies
import hu.repassylaszlo.tawa.portability.SettingsBackup
import hu.repassylaszlo.tawa.practice.PracticeEditorViewModel
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import hu.repassylaszlo.tawa.practice.PracticeOrder
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.OpenPractice
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingSettingsViewModel
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.SlotSittings
import hu.repassylaszlo.tawa.reminding.WaitingReminders
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.sync.PairingStore
import hu.repassylaszlo.tawa.sync.RELAY_URL
import hu.repassylaszlo.tawa.sync.Relay
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.sync.Sync
import hu.repassylaszlo.tawa.sync.SyncReminders
import hu.repassylaszlo.tawa.sync.SyncTables
import hu.repassylaszlo.tawa.sync.SyncViewModel
import hu.repassylaszlo.tawa.tracking.DayTimes
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.tracking.MalaLog
import hu.repassylaszlo.tawa.tracking.MantraCounter
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.StatisticsViewModel
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.GitHubRelease
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.SelfUpdate
import hu.repassylaszlo.tawa.update.UpdateDownload
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateViewModel
import hu.repassylaszlo.tawa.update.Updates
import kotlin.reflect.KClass
import kotlin.reflect.cast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Everything the app is made of, one of each: what Hilt does on Android. */
class AppGraph @Suppress("LongParameterList") constructor(
    folder: DataFolder,
    private val scope: CoroutineScope,
    private val timeProvider: TimeProvider = SystemTimeProvider(),
    keepAwake: () -> Unit = ::keepAwake,
    relay: RelayAddress = RelayAddress(RELAY_URL),
    release: LatestRelease = GitHubRelease(),
    installer: UpdateInstaller = updateInstaller(folder),
) : ViewModelProvider.Factory {
    internal val database = AppDatabase.open(folder.resolve(AppDatabase.DATABASE_NAME))
    private val dataStore = PreferenceDataStoreFactory.create { folder.resolve("settings.preferences_pb") }
    private val gong = Gong(scope)
    private val dates = SelfReschedulingCurrentDateSource(timeProvider)
    private val access = NotificationAccess { NotificationPermissionDecision.NOT_APPLICABLE }

    val settings = DesktopSettings(dataStore, scope)
    val texts = DesktopTextSource(settings)
    val autostart = Autostart(folder)
    val notices = PopupNotices { if (settings.choices.value.reminderGong) gong.play(GongSound.SMALL_BOWL) }

    private val alarms = LoopAlarms(notices)
    private val daos = database.daos()
    private val planner = OccurrencePlanner(daos, alarms, timeProvider, RESOLVE_DEADLINE_HOURS)
    internal val repository = PracticeRepository(daos, database, planner, timeProvider, alarms)
    internal val malaLog = MalaLog(database, dataStore, timeProvider)
    internal val entryWriter = EntryWriter(
        database.entryDao(), database.reminderOccurrenceDao(), alarms, notices, timeProvider, malaLog,
    )
    internal val counter = MantraCounter(database.mantraDao(), database.entryDao(), malaLog)
    private val settingsBackup =
        SettingsBackup(dataStore, SittingSettingsStore.KEYS + DesktopSettings.KEYS + Updates.KEYS)
    internal val exporter = BackupExporter(daos, timeProvider, settingsBackup)
    internal val importer = BackupImporter(daos, database, alarms, planner, settingsBackup)
    private val backupPlaces = DesktopBackupPlaces(folder)
    internal val safetyCopies = SafetyCopies(backupPlaces)
    internal val autoBackup = AutoBackup(dataStore, backupPlaces, exporter, timeProvider)
    internal val presetCreator =
        PresetCreator(repository, database.practiceDao(), database, timeProvider, PresetNames(texts))
    internal val reminderSettings = ReminderSettingsStore(dataStore)

    internal val sittingStore = SittingStore(FileSittingDisk(folder))
    private val openPractice = OpenPractice(sittingStore, repository, database, texts)
    internal val recorder = SittingRecorder(
        sittingStore, repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter,
        WaitingReminders(sittingStore, daos.reminderOccurrenceDao, alarms, timeProvider), openPractice,
    )
    private val signals = DesktopSittingSignals(gong, scope, keepAwake)
    internal val sittingSettings = SittingSettingsStore(dataStore)
    internal val timer = SittingTimer(signals, sittingStore, sittingSettings, timeProvider, recorder)

    internal val slotSittings = SlotSittings(repository, openPractice, sittingSettings)

    private val reminders = ReminderLoop(
        daos,
        planner,
        OccurrenceResolver(daos, alarms, RESOLVE_DEADLINE_HOURS),
        ReminderFireHandler(daos, notices, timeProvider, sittingStore),
        notices,
        timeProvider,
    )
    val answers = ReminderAnswers(daos, entryWriter, timer, recorder, slotSittings)

    internal val syncTables = SyncTables(
        database, daos, SyncReminders(alarms, planner), timeProvider, PresetNames(texts), malaLog,
    )
    val sync = Sync(Relay(relay), PairingStore(dataStore), syncTables, database)

    val updates = Updates(dataStore, release, timeProvider)
    private val selfUpdate =
        SelfUpdate(updates, installer, UpdateDownload(folder.resolve("updates")), timeProvider)

    private var day: LocalDate? = null

    /** Called every few seconds, for as long as the app runs. */
    suspend fun tick(paused: Boolean, presenting: Boolean) {
        val today = timeProvider.today()
        if (day != today) dates.refresh()
        day = today
        // By itself: the reminders do not wait for the network.
        scope.launch { updates.look(runningBuild()) }
        scope.launch { autoBackup.saveIfDue() }
        reminders.tick(paused, presenting)
    }

    /** Called as often as [tick]. The app is only replaced while it has nothing open and [isHidden] is true. */
    suspend fun update(isHidden: () -> Boolean) {
        selfUpdate.prepare(runningBuild())
        selfUpdate.installIfDue(runningBuild()) {
            isHidden() && notices.shown.value.isEmpty() && sittingStore.running.value == null
        }
    }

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
        FirstRunGateViewModel::class.java to {
            FirstRunGateViewModel(reminderSettings, dates)
        },
        OnboardingViewModel::class.java to { OnboardingViewModel(access, reminderSettings, alarms) },
        TodayViewModel::class.java to {
            TodayViewModel(
                repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter, alarms, access,
                reminderSettings, dates,
            )
        },
        PracticeListViewModel::class.java to {
            val order = PracticeOrder(database, database.mantraDao())
            PracticeListViewModel(repository, database.entryDao(), order, LanguageLocale(texts))
        },
        PracticesTodayViewModel::class.java to {
            PracticesTodayViewModel(
                repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter, dates,
            )
        },
        PracticeEditorViewModel::class.java to { PracticeEditorViewModel(repository, timeProvider) },
        SittingViewModel::class.java to {
            SittingViewModel(sittingStore, timer, recorder, slotSittings, sittingSettings)
        },
        SittingSettingsViewModel::class.java to { SittingSettingsViewModel(sittingSettings, Gong(scope)) },
        MantrasViewModel::class.java to {
            MantrasViewModel(database.mantraDao(), counter, malaLog, dates)
        },
        StatisticsViewModel::class.java to {
            val dayTimes = DayTimes(database, database.entryDao(), entryWriter, malaLog)
            StatisticsViewModel(database.statisticsDao(), database.entryDao(), dates, dayTimes)
        },
        SyncViewModel::class.java to { SyncViewModel(sync) },
        UpdateViewModel::class.java to { UpdateViewModel(updates, selfUpdate) },
        DataPortabilityViewModel::class.java to {
            DataPortabilityViewModel(exporter, importer, safetyCopies)
        },
        AutoBackupViewModel::class.java to { AutoBackupViewModel(autoBackup) },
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
