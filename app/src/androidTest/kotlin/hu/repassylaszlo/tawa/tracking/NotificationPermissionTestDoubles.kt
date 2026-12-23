package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.reminding.NotificationAccess
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf

/** [TodayViewModel]'s two notification-permission collaborators, set so that there is no banner. */
fun grantedNotificationPermission(): NotificationAccess = mockk {
    coEvery { decide(any()) } returns NotificationPermissionDecision.GRANTED
}

/** Nothing has been asked yet. */
fun neverAskedReminderSettingsStore(): ReminderSettingsStore = mockk {
    coEvery { hasRequestedNotificationPermission() } returns false
    every { presetsSkipped } returns flowOf(false)
}
