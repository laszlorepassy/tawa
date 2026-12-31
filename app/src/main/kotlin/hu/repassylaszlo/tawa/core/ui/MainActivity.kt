package hu.repassylaszlo.tawa.core.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.data.entity.OccurrenceState
import hu.repassylaszlo.tawa.core.data.mapper.practiceTypeOf
import hu.repassylaszlo.tawa.core.di.AppGraph
import hu.repassylaszlo.tawa.core.ui.platform.LocalViewModelFactory
import hu.repassylaszlo.tawa.core.ui.platform.VolumeKeys
import hu.repassylaszlo.tawa.core.ui.platform.VolumeKeysOwner
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.theme.TawaTheme
import hu.repassylaszlo.tawa.farewell.Farewell
import hu.repassylaszlo.tawa.reminding.ActionIntentContract
import hu.repassylaszlo.tawa.reminding.GeneralSection
import hu.repassylaszlo.tawa.reminding.Notice
import hu.repassylaszlo.tawa.reminding.NotificationPoster
import hu.repassylaszlo.tawa.reminding.ReminderQuestion
import hu.repassylaszlo.tawa.reminding.ReminderQuestionDialog
import hu.repassylaszlo.tawa.reminding.SettingsScreen
import hu.repassylaszlo.tawa.reminding.SittingNotifications
import hu.repassylaszlo.tawa.reminding.occurrenceId
import hu.repassylaszlo.tawa.reminding.phoneSignal
import hu.repassylaszlo.tawa.scheduling.ReplanOnResumeObserver
import hu.repassylaszlo.tawa.sync.ScanRow
import hu.repassylaszlo.tawa.sync.Sync
import hu.repassylaszlo.tawa.sync.SyncWorker
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The single launcher Activity. Hosts the main screens, the practice list, and the editor. */
@AndroidEntryPoint
class MainActivity : ComponentActivity(), VolumeKeysOwner {
    @Inject lateinit var replanOnResumeObserver: ReplanOnResumeObserver

    @Inject lateinit var viewModelFactory: ViewModelProvider.Factory

    @Inject lateinit var sync: Sync

    @Inject lateinit var graph: AppGraph

    @Inject lateinit var daos: Daos

    @Inject lateinit var notificationPoster: NotificationPoster

    override val volumeKeys = VolumeKeys()

    /** Counts the notification taps that arrived while the app was open; [TawaApp] goes to Today at each new value. */
    private var resetToTodaySignal by mutableStateOf(0)

    /** The reminder whose question is open: a tap on its notification asked for it. */
    private var questionNotice by mutableStateOf<Notice?>(null)

    private val question by lazy { ReminderQuestion(graph.reminderAnswers) { notificationPoster.cancel(it) } }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.localized().textScaled())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Follows the phone's light or dark setting; without the scrim the screen's own colour reaches the edge.
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        lifecycle.addObserver(replanOnResumeObserver)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { sync.run() } }
        // A sitting that is running is shown by the app itself; this makes sure its end is followed.
        lifecycleScope.launch { graph.followSittings() }
        notificationPoster.refreshOldNotifications()
        val openToday = savedInstanceState == null && intent.isNotificationTap()
        if (savedInstanceState == null && !intent.isFromRecents()) openQuestion(intent)
        setContent {
            TawaTheme {
                CompositionLocalProvider(LocalViewModelFactory provides viewModelFactory) {
                    Box(Modifier.fillMaxSize()) {
                        TawaApp(
                            settings = AppSettings(
                                screen = { SettingsScreen(general = { GeneralSection() }) },
                                signal = phoneSignal(),
                                scanSyncCode = { onCode -> ScanRow(onCode) },
                                farewell = Farewell(
                                    warning = Str.farewell_warning_android,
                                    uninstall = {
                                        startActivity(Intent(Intent.ACTION_DELETE, "package:$packageName".toUri()))
                                    },
                                ),
                            ),
                            openToday = openToday,
                            resetToTodaySignal = resetToTodaySignal,
                        )
                        questionNotice?.let { notice ->
                            ReminderQuestionDialog(
                                notice = notice,
                                question = question,
                                onAnswered = ::answered,
                                onClosed = { questionNotice = null },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Opens the question of the reminder a notification was tapped for. Only while its time is still open, and its
     * practice exists; otherwise the notification is taken down and only Today is there.
     */
    private fun openQuestion(intent: Intent) {
        val occurrenceId = intent.occurrenceId
        if (occurrenceId == ActionIntentContract.NO_OCCURRENCE_ID) return
        lifecycleScope.launch {
            val occurrence = daos.reminderOccurrenceDao.findById(occurrenceId)
            val practice = occurrence?.takeIf { it.state in OccurrenceState.OPEN }
                ?.let { daos.practiceDao.findById(it.practiceId) }
            if (practice == null) {
                notificationPoster.cancel(occurrenceId)
            } else {
                questionNotice = Notice(occurrenceId, practice.name, practiceTypeOf(practice.practiceType))
            }
        }
    }

    /** A question was answered: the answer is sent on with a short sync, as on leaving the app. */
    private fun answered() {
        questionNotice = null
        if (sync.isAvailable) SyncWorker.enqueue(applicationContext)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        volumeKeys.take(event.keyCode, event.action, event.repeatCount) || super.dispatchKeyEvent(event)

    /** What was recorded in the last moments may not have been sent yet. */
    override fun onStop() {
        super.onStop()
        if (sync.isAvailable) SyncWorker.enqueue(applicationContext)
    }

    /** `FLAG_ACTIVITY_SINGLE_TOP` brings a notification tap here when the app is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_FROM_REMINDER_NOTIFICATION, false)) {
            resetToTodaySignal++
            openQuestion(intent)
        }
    }

    companion object {
        /** Set by a reminder notification, to tell a tap on it from any other start of this Activity. */
        const val EXTRA_FROM_REMINDER_NOTIFICATION = "hu.repassylaszlo.tawa.EXTRA_FROM_REMINDER_NOTIFICATION"
    }
}

/**
 * Whether the system started an Activity again from the recent apps. It hands over the intent of the first start then,
 * so what that asked for was done already.
 */
internal fun Intent.isFromRecents(): Boolean = flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0

/** Whether a tap on a notification started the app, and not a return to it from the recent apps. */
private fun Intent.isNotificationTap(): Boolean =
    !isFromRecents() &&
        (
            action == SittingNotifications.ACTION_TAP ||
                getBooleanExtra(MainActivity.EXTRA_FROM_REMINDER_NOTIFICATION, false)
            )
