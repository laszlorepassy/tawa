package hu.repassylaszlo.tawa.onboarding

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import hu.repassylaszlo.tawa.R
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingComposeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun text(resId: Int) = ApplicationProvider.getApplicationContext<Context>().getString(resId)

    private fun twoRowState(permission: NotificationPermissionDecision, canScheduleExactAlarms: Boolean) =
        OnboardingUiState(
            pages = listOf(OnboardingPage.Intro, OnboardingPage.Permissions),
            index = 1,
            permission = permission,
            canScheduleExactAlarms = canScheduleExactAlarms,
        )

    private fun setPermissionsPage(state: OnboardingUiState) {
        composeTestRule.setContent {
            OnboardingScaffold(state = state, onPrimaryAction = {}) {
                OnboardingPermissionsPage(
                    permission = state.permission,
                    canScheduleExactAlarms = state.canScheduleExactAlarms,
                    onPermissionRequested = {},
                )
            }
        }
    }

    @Test
    fun bothRowsRenderTogetherWithNotificationsAboveExactAlarms() {
        setPermissionsPage(
            twoRowState(NotificationPermissionDecision.SHOULD_REQUEST, canScheduleExactAlarms = false),
        )

        val notificationTop = composeTestRule
            .onNodeWithText(text(R.string.onboarding_permission_should_request_body))
            .fetchSemanticsNode()
            .boundsInRoot.top
        val exactAlarmTop = composeTestRule
            .onNodeWithText(text(R.string.onboarding_exact_alarm_denied_body))
            .fetchSemanticsNode()
            .boundsInRoot.top

        assert(notificationTop < exactAlarmTop) {
            "expected the notification row (top=$notificationTop) above the exact-alarm row " +
                "(top=$exactAlarmTop)"
        }
    }

    @Test
    fun thePrimaryActionStaysEnabledWhenNotificationsAreBlockedAndExactAlarmsAreDenied() {
        setPermissionsPage(twoRowState(NotificationPermissionDecision.BLOCKED, canScheduleExactAlarms = false))
        composeTestRule.onNodeWithText(text(R.string.onboarding_action_finish)).assertIsEnabled()
    }

    @Test
    fun aNotApplicableNotificationStateRendersNoNotificationContentLeavingOnlyTheExactAlarmRow() {
        setPermissionsPage(
            OnboardingUiState(
                pages = listOf(OnboardingPage.Intro, OnboardingPage.Permissions),
                index = 1,
                permission = NotificationPermissionDecision.NOT_APPLICABLE,
                canScheduleExactAlarms = false,
            ),
        )

        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_denied_body)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_denied_action)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.onboarding_permission_should_request_body)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.onboarding_permission_blocked_body)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.onboarding_permission_granted_body)).assertDoesNotExist()
    }

    /** Only a tap may open the system settings. */
    @Test
    fun theDeniedExactAlarmRowNeverAutoLaunchesTheSettingsIntent() {
        setPermissionsPage(twoRowState(NotificationPermissionDecision.GRANTED, canScheduleExactAlarms = false))
        composeTestRule.waitForIdle()

        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(context.packageName, device.currentPackageName)
    }

    @Test
    fun theExactAlarmRowDropsItsAskAndShowsTheConfirmationOnTheSameCompositionWhenGrantedLive() {
        var canSchedule by mutableStateOf(false)
        composeTestRule.setContent {
            OnboardingPermissionsPage(
                permission = NotificationPermissionDecision.GRANTED,
                canScheduleExactAlarms = canSchedule,
                onPermissionRequested = {},
            )
        }

        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_denied_body)).assertExists()
        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_granted_body)).assertDoesNotExist()

        canSchedule = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_denied_body)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_denied_action)).assertDoesNotExist()
        composeTestRule.onNodeWithText(text(R.string.onboarding_exact_alarm_granted_body)).assertExists()
    }
}
