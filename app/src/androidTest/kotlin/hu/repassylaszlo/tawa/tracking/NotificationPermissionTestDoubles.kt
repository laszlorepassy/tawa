package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.reminding.NotificationPermission
import hu.repassylaszlo.tawa.reminding.NotificationPermissionDecision
import hu.repassylaszlo.tawa.reminding.ReminderSettingsStore
import io.mockk.coEvery
import io.mockk.mockk

/** [TodayViewModel]'s two notification-permission collaborators, set so that there is no banner. */
fun grantedNotificationPermission(): NotificationPermission = mockk {
    coEvery { decide(any(), any()) } returns NotificationPermissionDecision.GRANTED
}

/** Nothing has been asked yet. */
fun neverAskedReminderSettingsStore(): ReminderSettingsStore = mockk {
    coEvery { hasRequestedNotificationPermission() } returns false
}
