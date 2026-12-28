package hu.repassylaszlo.tawa.e2e

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.MainActivity
import hu.repassylaszlo.tawa.core.ui.appLanguage
import hu.repassylaszlo.tawa.core.ui.localized
import hu.repassylaszlo.tawa.core.ui.text.id
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.reminding.ActionIntentContract
import hu.repassylaszlo.tawa.reminding.reminderTapIntent
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val UI_TIMEOUT_MS = 15_000L
private const val GRANT_TIMEOUT_MS = 10_000L
private const val GRANT_POLL_INTERVAL_MS = 50L
private const val SEND_TIMEOUT_SECONDS = 10L

private const val REMINDED_PRACTICE = "Meditate"
/** Every sitting the tests start is one minute long; a longer one would also outlive its test. */
private const val PRACTICE_MINUTES = 1
private const val DELETED_PRACTICE = "Journal"

@RunWith(AndroidJUnit4::class)
class CoreFlowE2ETest {
    /** Empty: the tests clear the database first and launch `MainActivity` themselves. */
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private lateinit var fixture: CoreFlowTestFixture
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        fixture = CoreFlowTestFixture(context)
        runBlocking { fixture.reset() }
    }

    @After
    fun tearDown() {
        closeScenario()
        context.appLanguage = AppLanguage.SYSTEM
        fixture.close()
    }

    /**
     * A tap on a notification gives the activity a new intent, which ActivityScenario then stops following: its
     * close() would wait for DESTROYED forever. Finishing the activity ends it all the same.
     */
    private fun closeScenario() {
        val current = scenario ?: return
        scenario = null
        current.onActivity { it.finish() }
        instrumentation.waitForIdleSync()
    }

    /** The first start leads to a new practice, and a template to its page. */
    @Test
    fun aTemplateFillsTheFirstPractice() {
        launchFirstRunApp()
        finishOnboarding()
        openEditorFromStart()
        val mantra = string(PracticePreset.AVALOKITESHVARA.practice.nameRes.id)
        saveTemplate(context, mantra)
        awaitText(mantra)
        assertTrue(runBlocking { fixture.occurrencesFor(fixture.requirePracticeNamed(mantra).id) }.isNotEmpty())

        compose.onNodeWithText(mantra).performClick()
        theVolumeButtonsCountOnTheCountingScreen()
        openFromMenu(R.string.menu_statistics)
        awaitText(string(R.string.menu_statistics))

        // The next start opens the practices; a tap on a notification opens the reminders.
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitScreen(R.string.menu_practices)
        scenario?.close()
        scenario = ActivityScenario.launch(reminderTapIntent(context, ActionIntentContract.NO_OCCURRENCE_ID))
        awaitScreen(R.string.menu_reminders)
    }

    /** On the way there and back: the volume stays as it was. */
    private fun theVolumeButtonsCountOnTheCountingScreen() {
        val audio = context.getSystemService(AudioManager::class.java)
        fun volumes() = listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING).map(audio::getStreamVolume)
        val before = volumes()
        compose.onNodeWithText(string(R.string.mantras_counter)).performClick()
        awaitText(string(R.string.mantras_counter_hint))
        val device = UiDevice.getInstance(instrumentation)
        device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_UP)
        awaitExactText("1")
        device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_DOWN)
        awaitExactText("2")
        assertEquals(before, volumes())
        compose.onNodeWithContentDescription(string(R.string.action_back)).performClick()
        awaitTextGone(string(R.string.mantras_counter_hint))
    }

    @Test
    fun creatingAPracticeThroughTheUiDeliversItsReminderAndRecordsTheAnswerTappedOnIt() {
        grantNotificationPermission()
        launchFirstRunApp()
        finishOnboarding()
        fillInTheEditor(REMINDED_PRACTICE)
        clickInNavigation(R.string.menu_reminders)
        compose.onNodeWithText(string(R.string.today_notification_permission_banner)).assertDoesNotExist()
        relaunchOnboardedApp()
        awaitText(REMINDED_PRACTICE)

        val practice = runBlocking { fixture.requirePracticeNamed(REMINDED_PRACTICE) }
        val occurrence = runBlocking { fixture.latestArmedOccurrenceFor(practice.id) }
        runBlocking { fixture.database.practiceDao().setTimerMinutes(practice.id, PRACTICE_MINUTES) }

        fixture.fireArmedAlarmFor(occurrence)
        val posted = fixture.awaitPostedNotification(occurrence.id.toInt())
        // The practice's own name is all a reminder says.
        assertEquals(
            REMINDED_PRACTICE,
            posted.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        assertNull(posted.notification.extras.getCharSequence(Notification.EXTRA_TEXT))

        // The tap opens the question of this time in the app; its "Begin" starts the sitting.
        tap(posted.notification.contentIntent)
        awaitTextOrLogScreen(string(R.string.timer_begin))
        compose.onNodeWithText(string(R.string.timer_begin)).performClick()

        fixture.awaitNotificationCancelled(occurrence.id.toInt())
        assertTrue(runBlocking { fixture.entriesFor(practice.id) }.isEmpty())
        // TODO(web-terv 1c, on a device): the sitting's length and its end's Entry were checked through
        // TimerActivity.sittingStore, which is gone; they need a new accessor to the running sitting.
        // Its Close comes only when the countdown has run out: the sitting is one minute, and the wait allows for it.
        awaitTextOrLogScreen(string(R.string.timer_close), timeoutMs = (PRACTICE_MINUTES * 60 + 30) * 1000L)
        compose.onNodeWithText(string(R.string.timer_close)).performScrollTo().performClick()
    }

    /** [awaitText], and on a timeout the window's hierarchy is logged first, under TAWA_DEBUG. */
    private fun awaitTextOrLogScreen(label: String, timeoutMs: Long = UI_TIMEOUT_MS) {
        try {
            awaitText(label, timeoutMs)
        } catch (timeout: Throwable) {
            val dump = java.io.ByteArrayOutputStream()
            UiDevice.getInstance(instrumentation).dumpWindowHierarchy(dump)
            dump.toString().chunked(3000).forEach { android.util.Log.w("TAWA_DEBUG", it) }
            throw timeout
        }
    }

    @Test
    fun deletingAPracticeThroughTheUiRemovesItAndItsHistoryAndSilencesItsReminder() {
        launchFirstRunApp()
        finishOnboarding()
        fillInTheEditor(DELETED_PRACTICE)
        val practice = runBlocking { fixture.requirePracticeNamed(DELETED_PRACTICE) }
        val occurrence = runBlocking { fixture.latestArmedOccurrenceFor(practice.id) }

        // A new practice is followed by its page; deleting is at the end of its form.
        awaitContentDescription(string(R.string.practice_edit))
        compose.onNodeWithContentDescription(string(R.string.practice_edit)).performClick()
        awaitText(string(R.string.practice_editor_title_edit))
        compose.onNodeWithText(string(R.string.practice_list_delete)).performScrollTo().performClick()
        val confirm = hasText(string(R.string.practice_delete_dialog_confirm)) and hasAnyAncestor(isDialog())
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(confirm).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(confirm).performClick()
        awaitTextGone(DELETED_PRACTICE)

        relaunchOnboardedApp()
        compose.onNodeWithText(DELETED_PRACTICE).assertDoesNotExist()
        awaitText(string(R.string.practice_list_empty_active))

        assertNull(
            "deleting a practice must remove its row, unlike archiving",
            runBlocking { fixture.practiceNamed(DELETED_PRACTICE) },
        )
        assertTrue(
            "deleting a practice must remove every reminder occurrence it had",
            runBlocking { fixture.occurrencesFor(practice.id) }.isEmpty(),
        )
        assertTrue(
            "deleting a practice must remove every entry it had",
            runBlocking { fixture.entriesFor(practice.id) }.isEmpty(),
        )

        fixture.fireArmedAlarmFor(occurrence)
        fixture.assertNoNotificationPosted(occurrence.id.toInt())
    }

    /** The language changes in place on the Settings screen, and the templates are named in it. */
    @Test
    fun settingsSwitchTheAppToHungarianAndTheTemplatesWithIt() {
        val hungarian = context.localized(AppLanguage.HUNGARIAN)
        val mantra = hungarian.getString(PracticePreset.AVALOKITESHVARA.practice.nameRes.id)
        launchOnboardedApp()

        openFromMenu(R.string.menu_settings)
        awaitText(string(R.string.settings_language))
        compose.onNodeWithText(string(R.string.settings_language)).performClick()
        compose.onNodeWithText(string(R.string.settings_language_hungarian)).performClick()

        awaitText(hungarian.getString(R.string.settings_language))
        compose.onNode(hasText(hungarian.getString(R.string.menu_practices)) and hasClickAction()).performClick()
        val add = hungarian.getString(R.string.practice_list_add_practice)
        compose.onNodeWithText(add, substring = true).performClick()
        saveTemplate(hungarian, mantra)

        awaitText(mantra)
        assertTrue(runBlocking { fixture.occurrencesFor(fixture.requirePracticeNamed(mantra).id) }.isNotEmpty())
    }

    /** Fills the form of a new practice from a template and saves it. [language]: a context in the app's language. */
    private fun saveTemplate(language: Context, name: String) {
        awaitText(language.getString(R.string.presets_title))
        compose.onNodeWithText(language.getString(R.string.presets_title)).performClick()
        compose.onNodeWithText(name).performScrollTo().performClick()
        compose.onNodeWithText(language.getString(R.string.practice_editor_save)).performClick()
        awaitTextGone(language.getString(R.string.practice_editor_save))
    }

    /** The first screen offers the new practice; elsewhere the editor is already open. */
    private fun openEditorFromStart() {
        val start = compose.onAllNodesWithText(string(R.string.start_title))
        if (start.fetchSemanticsNodes().isEmpty()) return
        compose.onNodeWithText("+ ${string(R.string.practice_list_add_practice)}").performClick()
    }

    /** Names the practice, adds a reminder time and saves. */
    private fun fillInTheEditor(name: String) {
        openEditorFromStart()
        awaitText(string(R.string.practice_editor_name_label))
        compose.onNodeWithText(string(R.string.practice_editor_name_label)).performTextInput(name)
        compose.onNodeWithText(string(R.string.practice_editor_slot_add)).performScrollTo().performClick()
        compose.onNodeWithText(string(R.string.action_ok)).performClick()
        compose.onNodeWithText(string(R.string.practice_editor_save)).performClick()

        // The editor closes once the practice is stored; its name field also has the name.
        awaitTextGone(string(R.string.practice_editor_save))
        awaitText(name)
    }

    private fun launchFirstRunApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    /** Through the permissions page, where the system has any to ask for. */
    private fun finishOnboarding() {
        val finish = string(R.string.onboarding_action_finish)
        compose.waitUntil(UI_TIMEOUT_MS) {
            listOf(finish, string(R.string.practice_editor_save), string(R.string.start_title)).any {
                compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()
            }
        }
        if (compose.onAllNodesWithText(finish).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText(finish).performClick()
        }
    }

    /** Starts the app past the onboarding. */
    private fun launchOnboardedApp() {
        runBlocking { fixture.seedOnboardingDone() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitScreen(R.string.menu_practices)
    }

    /** Shows that what was done is stored, not only on screen. */
    private fun relaunchOnboardedApp() {
        scenario?.close()
        launchOnboardedApp()
    }

    /** Grants `POST_NOTIFICATIONS` outright, and waits for `NotificationManager` to agree. */
    private fun grantNotificationPermission() {
        instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        val deadline = System.currentTimeMillis() + GRANT_TIMEOUT_MS
        while (!notificationManager.areNotificationsEnabled() && System.currentTimeMillis() < deadline) {
            Thread.sleep(GRANT_POLL_INTERVAL_MS)
        }
        assertTrue(
            "POST_NOTIFICATIONS was granted but notifications still read as disabled after " +
                "${GRANT_TIMEOUT_MS}ms; the reminder would be suppressed for a reason unrelated to " +
                "what this test asserts",
            notificationManager.areNotificationsEnabled(),
        )
    }

    /** Sends the real content `PendingIntent`, as a tap on the notification does, and waits until it has gone out. */
    private fun tap(pending: PendingIntent) {
        val latch = CountDownLatch(1)
        pending.send(context, 0, null, { _, _, _, _, _ -> latch.countDown() }, null)
        assertTrue(
            "PendingIntent.OnFinished never fired — the tap was not delivered",
            latch.await(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS),
        )
    }

    /** From the navigation, or from its page "More". */
    private fun openFromMenu(label: Int) {
        if (label in listOf(R.string.menu_statistics, R.string.menu_settings, R.string.menu_about)) {
            clickInNavigation(R.string.menu_more)
        }
        clickInNavigation(label)
    }

    private fun clickInNavigation(label: Int) {
        val entry = hasText(string(label)) and hasClickAction()
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(entry).performClick()
    }

    private fun awaitScreen(label: Int) {
        val entry = hasText(string(label)) and isSelected()
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun string(resId: Int) = context.getString(resId)

    /** The screens are fed by Room, so an idle composition may still be empty. */
    private fun awaitText(label: String, timeoutMs: Long = UI_TIMEOUT_MS) {
        compose.waitUntil(timeoutMs) {
            compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitExactText(label: String) {
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun awaitTextGone(label: String) {
        compose.waitUntil(UI_TIMEOUT_MS) {
            compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun awaitContentDescription(label: String) {
        compose.waitUntil(UI_TIMEOUT_MS) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
