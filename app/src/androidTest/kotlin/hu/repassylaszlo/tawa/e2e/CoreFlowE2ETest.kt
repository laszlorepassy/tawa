package hu.repassylaszlo.tawa.e2e

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isNotDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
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
import hu.repassylaszlo.tawa.domain.model.EntryStatus
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.reminding.SittingPreferences
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.reminderTapIntent
import hu.repassylaszlo.tawa.scheduling.insertPractice
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

/** Away from the edge, where a swipe is the system's Back. */
private const val SWIPE_START = 0.3f
private const val REMINDED_PRACTICE = "Meditate"
private const val SLOT_MINUTES = 12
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
        scenario?.close()
        context.appLanguage = AppLanguage.SYSTEM
        fixture.close()
    }

    /** Ticking presets leads to Today, filled with exactly those: the default one can be unticked. */
    @Test
    fun tickingPresetsInOnboardingOpensTodayWithExactlyThosePractices() {
        launchFirstRunApp()
        compose.onNodeWithText(string(PracticePreset.DEFAULT.titleRes.id)).performClick()
        val ticked = listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA)
        ticked.forEach { compose.onNodeWithText(string(it.titleRes.id)).performClick() }
        finishOnboarding()

        awaitText(string(R.string.today_title))
        ticked.forEach { awaitText(string(it.titleRes.id)) }
        runBlocking {
            ticked.map { fixture.requirePracticeNamed(string(it.titleRes.id)) }.forEach {
                assertTrue(fixture.occurrencesFor(it.id).isNotEmpty())
            }
        }
        (PracticePreset.entries - ticked.toSet()).flatMap { it.practices }.forEach {
            compose.onNodeWithText(string(it.nameRes.id)).assertDoesNotExist()
        }

        // Nothing is recorded yet, the ticked mantra alone can be counted, and the timer has nothing running.
        openFromMenu(R.string.menu_statistics)
        awaitText(string(R.string.stats_empty))
        openFromMenu(R.string.menu_mantras)
        awaitText(string(PracticePreset.AVALOKITESHVARA.titleRes.id))
        compose.onNodeWithText(string(PracticePreset.OTHER_MANTRA.titleRes.id)).assertDoesNotExist()
        theVolumeButtonsCountOnTheCountingScreen()
        openFromMenu(R.string.menu_timer)
        awaitText(string(R.string.timer_start))

        // The next start opens where the app was left; a tap on a notification opens Today.
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(string(R.string.timer_start))
        closeTheMenu()
        scenario?.close()
        scenario = ActivityScenario.launch(reminderTapIntent(context))
        awaitText(string(R.string.today_title))
        compose.onNode(hasText(string(R.string.menu_statistics)) and hasClickAction()).assertIsNotDisplayed()
        compose.onNodeWithText(string(R.string.timer_start)).assertDoesNotExist()
    }

    /** On the way there and back: the volume stays as it was. */
    private fun theVolumeButtonsCountOnTheCountingScreen() {
        val audio = context.getSystemService(AudioManager::class.java)
        fun volumes() = listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING).map(audio::getStreamVolume)
        val before = volumes()
        compose.onNodeWithText(string(PracticePreset.AVALOKITESHVARA.titleRes.id)).performClick()
        awaitText(string(R.string.mantras_undo))
        val device = UiDevice.getInstance(instrumentation)
        device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_UP)
        awaitText("1")
        device.pressKeyCode(KeyEvent.KEYCODE_VOLUME_DOWN)
        awaitText("2")
        assertEquals(before, volumes())
        compose.onNodeWithContentDescription(string(R.string.action_back)).performClick()
        awaitTextGone(string(R.string.mantras_undo))
    }

    /** An app from before the default practice gets it at its next start; once deleted it stays away. */
    @Test
    fun theDefaultPracticeIsAddedOnceToAnAppInUse() {
        val name = string(PracticePreset.DEFAULT.titleRes.id)
        runBlocking { fixture.seedOnboardingDone(defaultPracticeOffered = false) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        closeTheMenu()
        awaitText(name)
        assertEquals("UNTIMED", runBlocking { fixture.requirePracticeNamed(name) }.practiceType)

        scenario?.close()
        runBlocking { fixture.database.practiceDao().deleteAll() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(string(R.string.today_title))
        compose.waitForIdle()
        assertNull(runBlocking { fixture.practiceNamed(name) })
    }

    @Test
    fun theMenuOpensWithASwipeAndClosesWithBack() {
        launchOnboardedApp()
        val statistics = hasText(string(R.string.menu_statistics)) and hasClickAction()
        compose.onNode(statistics).assertIsNotDisplayed()

        compose.onRoot().performTouchInput { swipeRight(startX = width * SWIPE_START) }
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onNode(statistics).isDisplayed() }
        UiDevice.getInstance(instrumentation).pressBack()
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onNode(statistics).isNotDisplayed() }
        awaitText(string(R.string.today_title))
    }

    @Test
    fun creatingAPracticeThroughTheUiDeliversItsReminderAndRecordsTheAnswerTappedOnIt() {
        grantNotificationPermission()
        launchFirstRunApp()
        finishOnboarding()
        awaitText(string(R.string.today_title))
        compose.onNodeWithText(string(R.string.today_notification_permission_banner)).assertDoesNotExist()

        openFromTheThreeDots(context, R.string.today_add_practice)
        fillInTheEditor(REMINDED_PRACTICE)
        relaunchOnboardedApp()
        awaitText(REMINDED_PRACTICE)

        val practice = runBlocking { fixture.requirePracticeNamed(REMINDED_PRACTICE) }
        val occurrence = runBlocking { fixture.latestArmedOccurrenceFor(practice.id) }
        runBlocking {
            val slots = fixture.database.reminderSlotDao()
            slots.update(slots.findByPracticeId(practice.id).single().copy(timerMinutes = SLOT_MINUTES))
        }

        fixture.fireArmedAlarmFor(occurrence)
        val posted = fixture.awaitPostedNotification(occurrence.id.toInt())
        // The practice's own name is all a reminder says.
        assertEquals(
            REMINDED_PRACTICE,
            posted.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        )
        assertNull(posted.notification.extras.getCharSequence(Notification.EXTRA_TEXT))

        val yes = posted.notification.actions.first { it.title == string(R.string.notification_action_yes) }
        send(yes)

        val entry = fixture.awaitValue { runBlocking { fixture.entriesFor(practice.id).firstOrNull() } }
        assertNotNull("Tapping Yes must persist an Entry through AnswerWorker", entry)
        assertEquals(EntryStatus.COMPLETED.name, entry?.status)
        assertEquals("the answer credits the day the reminder was for", occurrence.scheduledDate, entry?.date)
        fixture.awaitNotificationCancelled(occurrence.id.toInt())
        // The countdown that Yes opens is as long as this reminder's sitting, not the practice's.
        assertEquals(SLOT_MINUTES, fixture.awaitValue { SittingStore(SittingPreferences(context)).running.value }?.minutes)
    }

    @Test
    fun deletingAPracticeThroughTheUiRemovesItAndItsHistoryAndSilencesItsReminder() {
        launchOnboardedApp()
        addPracticeThroughTheUi(DELETED_PRACTICE)
        val practice = runBlocking { fixture.requirePracticeNamed(DELETED_PRACTICE) }
        val occurrence = runBlocking { fixture.latestArmedOccurrenceFor(practice.id) }

        compose.onNodeWithContentDescription(string(R.string.practice_list_more_options)).performClick()
        compose.onNodeWithText(string(R.string.practice_list_delete)).performClick()
        awaitText(string(R.string.practice_delete_dialog_confirm))
        compose.onNodeWithText(string(R.string.practice_delete_dialog_confirm)).performClick()
        awaitTextGone(DELETED_PRACTICE)

        relaunchOnboardedApp()
        compose.onNodeWithText(DELETED_PRACTICE).assertDoesNotExist()
        awaitText(string(PracticePreset.TAWA.titleRes.id))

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

    /** The language changes in place on the Settings screen, and the presets can be opened again from the reminders. */
    @Test
    fun settingsSwitchTheAppToHungarianAndOfferThePresetsAgain() {
        val hungarian = context.localized(AppLanguage.HUNGARIAN)
        val mantra = hungarian.getString(PracticePreset.AVALOKITESHVARA.titleRes.id)
        // Without a practice the reminders are the presets themselves.
        runBlocking { fixture.database.insertPractice() }
        launchOnboardedApp()

        openFromMenu(R.string.menu_settings)
        awaitText(string(R.string.settings_language))
        compose.onNodeWithText(string(R.string.settings_language)).performClick()
        compose.onNodeWithText(string(R.string.settings_language_hungarian)).performClick()

        awaitText(hungarian.getString(R.string.settings_language))
        compose.onNodeWithContentDescription(hungarian.getString(R.string.menu_open)).performClick()
        compose.onNode(hasText(hungarian.getString(R.string.menu_reminders)) and hasClickAction()).performClick()
        openFromTheThreeDots(hungarian, R.string.presets_title)
        awaitText(mantra)
        compose.onNodeWithText(mantra).performClick()
        compose.onNodeWithText(hungarian.getString(R.string.presets_add)).performScrollTo().performClick()

        awaitText(hungarian.getString(R.string.menu_reminders))
        awaitText(mantra)
        assertTrue(runBlocking { fixture.occurrencesFor(fixture.requirePracticeNamed(mantra).id) }.isNotEmpty())
    }

    /**
     * Today -> Manage practices -> "+" -> name -> "Add" a reminder time -> Save, ending on the practice list with
     * the new practice visible.
     */
    private fun addPracticeThroughTheUi(name: String) {
        awaitContentDescription(string(R.string.today_manage_practices))
        compose.onNodeWithContentDescription(string(R.string.today_manage_practices)).performClick()

        awaitContentDescription(string(R.string.practice_list_add_practice))
        compose.onNodeWithContentDescription(string(R.string.practice_list_add_practice)).performClick()
        fillInTheEditor(name)
    }

    /** Names the practice, adds a reminder time and saves. */
    private fun fillInTheEditor(name: String) {
        awaitText(string(R.string.practice_editor_name_label))
        compose.onNodeWithText(string(R.string.practice_editor_name_label)).performTextInput(name)
        compose.onNodeWithText(string(R.string.practice_editor_slot_add)).performScrollTo().performClick()
        compose.onNodeWithText(string(R.string.practice_editor_save)).performClick()

        // The editor closes once the practice is stored; its name field also has the name.
        awaitTextGone(string(R.string.practice_editor_save))
        awaitText(name)
    }

    private fun launchFirstRunApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(string(R.string.onboarding_screen1_title))
    }

    /** From the presets page through the permissions page. */
    private fun finishOnboarding() {
        val first = listOf(R.string.onboarding_action_continue, R.string.onboarding_action_skip).map(::string)
            .first { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(first).performClick()
        if (compose.onAllNodesWithText(string(R.string.onboarding_action_finish)).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText(string(R.string.onboarding_action_finish)).performClick()
        }
        closeTheMenu()
    }

    /** Starts the app past the onboarding. */
    private fun launchOnboardedApp() {
        runBlocking { fixture.seedOnboardingDone() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(string(R.string.today_title))
        closeTheMenu()
    }

    /** The menu is open when the app opens, over its screen. */
    private fun closeTheMenu() {
        val statistics = hasText(string(R.string.menu_statistics)) and hasClickAction()
        compose.waitUntil(UI_TIMEOUT_MS) {
            compose.onAllNodes(statistics).fetchSemanticsNodes().isNotEmpty() && compose.onNode(statistics).isDisplayed()
        }
        UiDevice.getInstance(instrumentation).pressBack()
        compose.waitUntil(UI_TIMEOUT_MS) { compose.onNode(statistics).isNotDisplayed() }
    }

    /** [language]: a context in the language of the app. */
    private fun openFromTheThreeDots(language: Context, label: Int) {
        awaitContentDescription(language.getString(R.string.practice_list_more_options))
        compose.onNodeWithContentDescription(language.getString(R.string.practice_list_more_options)).performClick()
        compose.onNodeWithText(language.getString(label)).performClick()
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

    /** Sends the real `PendingIntent`, as a tap does, and waits until `ActionReceiver.onReceive()` has returned. */
    private fun send(action: Notification.Action) {
        val latch = CountDownLatch(1)
        action.actionIntent.send(context, 0, null, { _, _, _, _, _ -> latch.countDown() }, null)
        assertTrue(
            "PendingIntent.OnFinished never fired — the broadcast was not delivered",
            latch.await(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS),
        )
    }

    private fun openFromMenu(label: Int) {
        awaitContentDescription(string(R.string.menu_open))
        compose.onNodeWithContentDescription(string(R.string.menu_open)).performClick()
        compose.onNode(hasText(string(label)) and hasClickAction()).performClick()
    }

    private fun string(resId: Int) = context.getString(resId)

    /** The screens are fed by Room, so an idle composition may still be empty. */
    private fun awaitText(label: String) {
        compose.waitUntil(UI_TIMEOUT_MS) {
            compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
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
