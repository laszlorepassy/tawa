package hu.repassylaszlo.tawa.core.ui.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class PersistentStorageAdviceTest {

    private fun state(
        supported: Boolean = true,
        persisted: Boolean = false,
        dismissed: Boolean = false,
        refused: Boolean = false,
        browser: PersistBrowser = PersistBrowser.OTHER,
        installed: Boolean = false,
    ) = PersistState(supported, persisted, dismissed, refused, browser, installed)

    @Test
    fun `a page that is kept permanently is never asked again`() {
        assertEquals(PersistNotice.Hidden, persistNoticeFor(state(persisted = true)))
        assertEquals(PersistNotice.Hidden, persistNoticeFor(state(persisted = true, refused = true)))
    }

    @Test
    fun `a stored choice of Later or OK hides the offer at the start`() {
        assertEquals(PersistNotice.Hidden, persistNoticeFor(state(dismissed = true)))
    }

    @Test
    fun `an undismissed page without permanent storage is offered the request`() {
        assertEquals(PersistNotice.Ask(PersistHint.NONE), persistNoticeFor(state()))
    }

    @Test
    fun `a refusal on this visit is shown even though it is also stored as dismissed`() {
        val refusal = state(refused = true, dismissed = true, browser = PersistBrowser.CHROMIUM)
        assertEquals(PersistNotice.Refused(PersistHint.CHROMIUM_AUTOMATIC), persistNoticeFor(refusal))
    }

    @Test
    fun `a browser that cannot ask gets the backup advice, until it is dismissed`() {
        assertEquals(PersistNotice.Unsupported, persistNoticeFor(state(supported = false)))
        assertEquals(PersistNotice.Hidden, persistNoticeFor(state(supported = false, dismissed = true)))
    }

    @Test
    fun `the hint follows the browser family`() {
        assertEquals(PersistHint.FIREFOX_PROMPT, persistHintFor(PersistBrowser.FIREFOX, installed = false))
        assertEquals(PersistHint.CHROMIUM_AUTOMATIC, persistHintFor(PersistBrowser.CHROMIUM, installed = false))
        assertEquals(PersistHint.CHROMIUM_AUTOMATIC, persistHintFor(PersistBrowser.CHROMIUM, installed = true))
        assertEquals(PersistHint.NONE, persistHintFor(PersistBrowser.OTHER, installed = false))
    }

    @Test
    fun `an iPhone page not on the Home Screen is told to add it, an installed one is not`() {
        assertEquals(PersistHint.IOS_ADD_TO_HOME_SCREEN, persistHintFor(PersistBrowser.IOS, installed = false))
        assertEquals(PersistHint.NONE, persistHintFor(PersistBrowser.IOS, installed = true))
    }

    @Test
    fun `the browser family is read from the user agent`() {
        // iPhone Safari, and Chrome and Firefox on iOS (they are WebKit underneath, and say iPhone too).
        assertEquals(
            PersistBrowser.IOS,
            persistBrowserOf("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Version/18.0 Mobile/15E148 Safari/604.1"),
        )
        assertEquals(
            PersistBrowser.IOS,
            persistBrowserOf("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 CriOS/130.0 Mobile/15E148 Safari/604.1"),
        )
        assertEquals(
            PersistBrowser.FIREFOX,
            persistBrowserOf("Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:130.0) Gecko/20100101 Firefox/130.0"),
        )
        assertEquals(
            PersistBrowser.CHROMIUM,
            persistBrowserOf("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"),
        )
        assertEquals(
            PersistBrowser.CHROMIUM,
            persistBrowserOf("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0"),
        )
        assertEquals(
            PersistBrowser.OTHER,
            persistBrowserOf("Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15"),
        )
    }
}
