package hu.repassylaszlo.tawa.desktop

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class SingleInstanceTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the first copy hears what a second start asks`() {
        val data = DataFolder(folder.root, isTrial = true)
        val received = LinkedBlockingQueue<Request>()
        assertNotNull(SingleInstance.claim(data)).listen(received::add)
        for (request in Request.entries) {
            SingleInstance.send(data, request)
            assertEquals(request, received.poll(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `without a running copy there is nobody to ask`() {
        val data = DataFolder(folder.root, isTrial = true)
        SingleInstance.send(data, Request.SHOW)
        SingleInstance.quitRunning(data)
    }

    @Test
    fun `a damaged port file is as if the running copy could not be reached`() {
        val data = DataFolder(folder.root, isTrial = true)
        for (text in listOf("", "port", "99999", "-1", "99999999999")) {
            data.resolve("tawa.port").writeText(text)
            SingleInstance.send(data, Request.SHOW)
        }
    }
}
