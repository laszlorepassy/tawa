package hu.repassylaszlo.tawa.reminding

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before

private const val OCCURRENCE_ID = 42L

class NotificationPosterTest {
    private val context = mockk<Context>(relaxed = true)
    private val manager = mockk<NotificationManagerCompat>(relaxUnitFun = true)
    private lateinit var poster: NotificationPoster

    @Before
    fun setUp() {
        mockkStatic(NotificationManagerCompat::class)
        every { NotificationManagerCompat.from(context) } returns manager
        poster = NotificationPoster(context)
    }

    @After
    fun tearDown() = unmockkStatic(NotificationManagerCompat::class)

    @Test
    fun `notifications disabled at the system level blocks posting`() {
        every { manager.areNotificationsEnabled() } returns false

        assertFalse(poster.canPost())
    }

    @Test
    fun `enabled with no channel queried yet defaults to postable`() {
        every { manager.areNotificationsEnabled() } returns true
        every { manager.getNotificationChannel(any()) } returns null

        assertTrue(poster.canPost())
    }

    @Test
    fun `enabled but the channel itself is muted blocks posting`() {
        val mutedChannel = mockk<NotificationChannel>()
        every { mutedChannel.importance } returns NotificationManager.IMPORTANCE_NONE
        every { manager.areNotificationsEnabled() } returns true
        every { manager.getNotificationChannel(any()) } returns mutedChannel

        assertFalse(poster.canPost())
    }

    @Test
    fun `enabled with an active channel is postable`() {
        val activeChannel = mockk<NotificationChannel>()
        every { activeChannel.importance } returns NotificationManager.IMPORTANCE_HIGH
        every { manager.areNotificationsEnabled() } returns true
        every { manager.getNotificationChannel(any()) } returns activeChannel

        assertTrue(poster.canPost())
    }

    @Test
    fun `the gate is re-checked on every call, never cached from a prior post`() {
        every { manager.areNotificationsEnabled() } returns true andThen false
        every { manager.getNotificationChannel(any()) } returns null

        assertTrue(poster.canPost())
        assertFalse(poster.canPost())
        verify(exactly = 2) { manager.areNotificationsEnabled() }
    }

    @Test
    fun `postReminder skips notify entirely and reports no post when posting is blocked`() = runTest {
        every { manager.areNotificationsEnabled() } returns false

        assertFalse(poster.postReminder(OCCURRENCE_ID, "Meditate"))

        verify(exactly = 0) { manager.notify(any<Int>(), any()) }
    }
}
