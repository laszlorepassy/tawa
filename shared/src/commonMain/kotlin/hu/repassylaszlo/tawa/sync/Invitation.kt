package hu.repassylaszlo.tawa.sync

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull

private val INVITE_LIMIT = 15.seconds

/** Whether the device that shows the code of [guest] left to join those with [code]. */
internal suspend fun Relay.invite(guest: SyncSecret, code: String): Boolean = try {
    withTimeoutOrNull(INVITE_LIMIT) {
        connect(guest, newDeviceName()) { opened ->
            opened.waitFor(SyncEvent.PeerHere)
            opened.send(SyncMessage.Invite(code))
            opened.waitFor(SyncEvent.PeerGone)
            true
        }
    } ?: false
} catch (_: IOException) {
    false
}

private suspend fun RelayConnection.waitFor(event: SyncEvent) {
    do {
        val next = events.receive()
    } while (next != event)
}
