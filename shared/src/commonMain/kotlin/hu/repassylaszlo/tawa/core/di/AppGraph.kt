package hu.repassylaszlo.tawa.core.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.daos
import hu.repassylaszlo.tawa.core.time.SelfReschedulingCurrentDateSource
import hu.repassylaszlo.tawa.core.time.SystemTimeProvider
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.FirstRunGateViewModel
import hu.repassylaszlo.tawa.core.ui.LanguageLocale
import hu.repassylaszlo.tawa.core.ui.MarkdownTextsFactory
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.onboarding.OnboardingViewModel
import hu.repassylaszlo.tawa.portability.AutoBackup
import hu.repassylaszlo.tawa.portability.AutoBackupViewModel
import hu.repassylaszlo.tawa.portability.BackupExporter
import hu.repassylaszlo.tawa.portability.BackupImporter
import hu.repassylaszlo.tawa.portability.BackupPlaces
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExportViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExporter
import hu.repassylaszlo.tawa.portability.SafetyCopies
import hu.repassylaszlo.tawa.portability.SettingKeys
import hu.repassylaszlo.tawa.portability.SettingsBackup
import hu.repassylaszlo.tawa.practice.PracticeEditorViewModel
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import hu.repassylaszlo.tawa.practice.PracticeOrder
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.practice.PresetCreator
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.reminding.ComeBackReminder
import hu.repassylaszlo.tawa.reminding.ComeBackStore
import hu.repassylaszlo.tawa.reminding.ComeBackViewModel
import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.OpenPractice
import hu.repassylaszlo.tawa.reminding.ReminderAnswers
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingDisk
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingSettingsViewModel
import hu.repassylaszlo.tawa.reminding.SittingSignals
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.reminding.SlotSittings
import hu.repassylaszlo.tawa.reminding.SoundPreview
import hu.repassylaszlo.tawa.reminding.WaitingReminders
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderAlarms
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.scheduling.ReminderNotices
import hu.repassylaszlo.tawa.sync.PairingStore
import hu.repassylaszlo.tawa.sync.Relay
import hu.repassylaszlo.tawa.sync.RelayAddress
import hu.repassylaszlo.tawa.sync.Sync
import hu.repassylaszlo.tawa.sync.SyncLog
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
import hu.repassylaszlo.tawa.update.LatestRelease
import hu.repassylaszlo.tawa.update.SelfUpdate
import hu.repassylaszlo.tawa.update.UpdateInstaller
import hu.repassylaszlo.tawa.update.UpdateStorage
import hu.repassylaszlo.tawa.update.UpdateViewModel
import hu.repassylaszlo.tawa.update.Updates
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** For the sync to send what waits as the app closes; it gives up by itself sooner. */
private val SYNC_STOP_LIMIT = 8.seconds

/**
 * What differs between the platforms. Each platform makes these and hands them to [AppGraph], which builds the rest
 * the same way everywhere.
 */
interface AppParts {
    val database: AppDatabase
    val dataStore: DataStore<Preferences>
    val texts: TextSource

    /** The settings that only this platform has, which go into the backup as well. */
    val settingKeys: SettingKeys
    val alarms: ReminderAlarms
    val notices: ReminderNotices
    val notificationAccess: NotificationAccess
    val signals: SittingSignals
    val sittingDisk: SittingDisk
    val backupPlaces: BackupPlaces
    val release: LatestRelease
    val installer: UpdateInstaller
    val updateStorage: UpdateStorage
    val relay: RelayAddress

    /** A new one each time: a screen that plays a sound for a preview gets its own. */
    fun newSoundPreview(): SoundPreview

    /** Whether a reminder is on screen, so the app must not be replaced now. */
    fun hasOpenNotices(): Boolean

    /** The build that is running, `null` when it runs from the source. */
    fun appBuild(): AppBuild?
}

/** Everything the app is made of, one of each: what Hilt does on Android. */
class AppGraph(
    private val parts: AppParts,
    private val scope: CoroutineScope,
    val timeProvider: TimeProvider = SystemTimeProvider(),
    /** The wait of the sitting timer, see [SittingTimer]: the web passes its worker timer. */
    private val pause: suspend (Long) -> Unit = { delay(it) },
) : ViewModelProvider.Factory {
    val database: AppDatabase = parts.database
    private val dataStore = parts.dataStore
    val texts: TextSource = parts.texts
    val dates = SelfReschedulingCurrentDateSource(timeProvider)
    private val access = parts.notificationAccess

    private val alarms = parts.alarms
    val daos = database.daos()
    val planner = OccurrencePlanner(daos, alarms, timeProvider, RESOLVE_DEADLINE_HOURS)
    val repository = PracticeRepository(daos, database, planner, timeProvider, alarms)
    val malaLog = MalaLog(database, dataStore, timeProvider)
    val entryWriter = EntryWriter(
        database.entryDao(), database.reminderOccurrenceDao(), alarms, parts.notices, timeProvider, malaLog,
    )
    val counter = MantraCounter(database.mantraDao(), database.entryDao(), malaLog)
    private val settingsBackup = SettingsBackup(
        dataStore, SittingSettingsStore.KEYS + parts.settingKeys + Updates.KEYS + ComeBackStore.KEYS,
    )
    val exporter = BackupExporter(daos, timeProvider, settingsBackup)
    val importer = BackupImporter(daos, database, alarms, planner, settingsBackup)
    val autoBackup = AutoBackup(dataStore, parts.backupPlaces, exporter, timeProvider)
    val safetyCopies = SafetyCopies(parts.backupPlaces)
    val presetCreator =
        PresetCreator(repository, database.practiceDao(), database, timeProvider, PresetNames(texts))
    val reminderSettings = ReminderSettingsStore(dataStore)

    val sittingStore = SittingStore(parts.sittingDisk)
    private val openPractice = OpenPractice(sittingStore, repository, database, texts)
    val recorder = SittingRecorder(
        sittingStore, repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter,
        WaitingReminders(sittingStore, daos.reminderOccurrenceDao, alarms, timeProvider), openPractice,
    )
    val sittingSettings = SittingSettingsStore(dataStore)
    val timer = SittingTimer(parts.signals, sittingStore, sittingSettings, timeProvider, recorder, pause)

    val slotSittings = SlotSittings(repository, openPractice, sittingSettings)

    /** What the answers of a reminder write. Each platform wraps them in its own `ReminderQuestion`. */
    val reminderAnswers = ReminderAnswers(daos, entryWriter, timer, recorder, slotSittings)

    /** What a reminder that came due does. The platform posts it; the reminder work calls this. */
    val fireHandler = ReminderFireHandler(daos, parts.notices, timeProvider, sittingStore)
    val resolver = OccurrenceResolver(daos, alarms, RESOLVE_DEADLINE_HOURS)

    val syncTables = SyncTables(
        database, daos, SyncReminders(alarms, planner), timeProvider, PresetNames(texts), malaLog, sittingSettings,
    )
    val sync = Sync(
        Relay(parts.relay), PairingStore(dataStore), syncTables, database, SyncLog(dataStore, timeProvider),
    )

    private val comeBackStore = ComeBackStore(dataStore)
    val comeBack = ComeBackReminder(daos, comeBackStore, timeProvider, sittingStore) { sync.once() }

    val updates = Updates(dataStore, parts.release, timeProvider)
    val selfUpdate = SelfUpdate(updates, parts.installer, parts.updateStorage, timeProvider)

    private var day: LocalDate? = null

    /**
     * Called every few seconds, for as long as the app runs. The platform calls its reminders as well, see
     * `DesktopReminders` for the desktop.
     */
    suspend fun tick() {
        val today = timeProvider.today()
        if (day != today) dates.refresh()
        day = today
        // By itself: the reminders do not wait for the network.
        scope.launch { updates.look(parts.appBuild()) }
        scope.launch { autoBackup.saveIfDue() }
    }

    /** Called as often as [tick]. The app is only replaced while it has nothing open and [isHidden] is true. */
    suspend fun update(isHidden: () -> Boolean) {
        selfUpdate.prepare(parts.appBuild())
        selfUpdate.installIfDue(parts.appBuild()) {
            isHidden() && !parts.hasOpenNotices() && sittingStore.running.value == null
        }
    }

    suspend fun followSittings() = timer.followToEnd()

    /**
     * The app is closing: a sitting ends with it, and only its minutes so far are recorded. [syncing] runs [Sync.run];
     * it is stopped first, so that it can still send what waits.
     */
    suspend fun close(syncing: Job? = null) {
        timer.keepForRestart()
        recorder.settle()
        withTimeoutOrNull(SYNC_STOP_LIMIT) { syncing?.cancelAndJoin() }
        database.close()
    }

    /** The system is shutting down, so there is only time to put the sitting away. */
    fun keepSitting() = timer.keepForRestart()

    private val viewModels: Map<KClass<*>, () -> ViewModel> = mapOf(
        FirstRunGateViewModel::class to {
            FirstRunGateViewModel(reminderSettings, dates)
        },
        OnboardingViewModel::class to { OnboardingViewModel(access, reminderSettings, alarms) },
        TodayViewModel::class to {
            TodayViewModel(
                repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter, alarms, access,
                reminderSettings, dates, reminderAnswers,
            )
        },
        PracticeListViewModel::class to {
            val order = PracticeOrder(database, database.mantraDao())
            PracticeListViewModel(repository, database.entryDao(), order, LanguageLocale(texts))
        },
        PracticesTodayViewModel::class to {
            PracticesTodayViewModel(
                repository, database.entryDao(), database.reminderOccurrenceDao(), entryWriter, dates,
            )
        },
        PracticeEditorViewModel::class to { PracticeEditorViewModel(repository, timeProvider) },
        SittingViewModel::class to {
            SittingViewModel(sittingStore, timer, recorder, slotSittings, sittingSettings)
        },
        SittingSettingsViewModel::class to { SittingSettingsViewModel(sittingSettings, parts.newSoundPreview()) },
        MantrasViewModel::class to {
            MantrasViewModel(database.mantraDao(), counter, malaLog, dates)
        },
        StatisticsViewModel::class to {
            val dayTimes = DayTimes(database, database.entryDao(), entryWriter, malaLog)
            StatisticsViewModel(database.statisticsDao(), database.entryDao(), dates, dayTimes)
        },
        ComeBackViewModel::class to { ComeBackViewModel(comeBackStore) },
        SyncViewModel::class to { SyncViewModel(sync) },
        UpdateViewModel::class to { UpdateViewModel(updates, selfUpdate) },
        DataPortabilityViewModel::class to {
            DataPortabilityViewModel(exporter, importer, safetyCopies)
        },
        AutoBackupViewModel::class to { AutoBackupViewModel(autoBackup) },
        MarkdownExportViewModel::class to {
            val exporter = MarkdownExporter(repository, database.entryDao(), MarkdownTextsFactory(texts))
            MarkdownExportViewModel(exporter, timeProvider)
        },
    )

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
        val make = requireNotNull(viewModels[modelClass]) { "$modelClass is not in AppGraph" }
        return make() as T
    }
}
