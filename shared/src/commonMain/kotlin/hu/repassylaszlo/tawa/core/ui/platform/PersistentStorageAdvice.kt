package hu.repassylaszlo.tawa.core.ui.platform

/**
 * The browser families whose handling of persistent storage differs (see the web app's notice). Every iPhone and iPad
 * browser is Safari underneath, so iOS is one family whatever the browser is called.
 */
enum class PersistBrowser { FIREFOX, CHROMIUM, IOS, OTHER }

/**
 * What the web page knows about its storage: [supported] says that `navigator.storage.persist` exists, [persisted] that
 * the browser keeps the data permanently, [dismissed] that the user chose *Later* or *OK* (stored, so it is not asked
 * again at the start), and [refused] that the request made on this visit was answered no.
 */
data class PersistState(
    val supported: Boolean,
    val persisted: Boolean,
    val dismissed: Boolean,
    val refused: Boolean,
    val browser: PersistBrowser,
    val installed: Boolean,
)

/** The browser-specific sentence that goes with the notice. [NONE] adds nothing. */
enum class PersistHint { FIREFOX_PROMPT, CHROMIUM_AUTOMATIC, IOS_ADD_TO_HOME_SCREEN, NONE }

sealed interface PersistNotice {
    /** Nothing to say: the data is kept permanently, or the user has already answered. */
    data object Hidden : PersistNotice

    /** Offers the request, with a button that makes it. */
    data class Ask(val hint: PersistHint) : PersistNotice

    /** The request was answered no on this visit: says so, and what to do instead. */
    data class Refused(val hint: PersistHint) : PersistNotice

    /** The browser has no way to ask: only the advice to keep backups. */
    data object Unsupported : PersistNotice
}

/**
 * Which notice to show. A kept (or granted) storage is never nagged about. A refusal on this visit is shown until its
 * *OK*, even though the refusal is also stored as dismissed, so that the next start does not show it again.
 */
fun persistNoticeFor(state: PersistState): PersistNotice = when {
    state.persisted -> PersistNotice.Hidden
    !state.supported -> if (state.dismissed) PersistNotice.Hidden else PersistNotice.Unsupported
    state.refused -> PersistNotice.Refused(persistHintFor(state.browser, state.installed))
    state.dismissed -> PersistNotice.Hidden
    else -> PersistNotice.Ask(persistHintFor(state.browser, state.installed))
}

/**
 * The advice for the browser. Firefox asks the user itself. Chromium decides silently by use and installation, so the
 * advice is to install it. On iPhone the page must be on the Home Screen, which is only needed while it is not there.
 */
fun persistHintFor(browser: PersistBrowser, installed: Boolean): PersistHint = when (browser) {
    PersistBrowser.FIREFOX -> PersistHint.FIREFOX_PROMPT
    PersistBrowser.CHROMIUM -> PersistHint.CHROMIUM_AUTOMATIC
    PersistBrowser.IOS -> if (installed) PersistHint.NONE else PersistHint.IOS_ADD_TO_HOME_SCREEN
    PersistBrowser.OTHER -> PersistHint.NONE
}

/**
 * The browser family from the user agent. iPhone and iPod (and the iPad's own Safari) come first, since every iOS
 * browser says `iPhone` and also names its own engine; Edge and Opera also say `Chrome/`, so they are Chromium.
 */
fun persistBrowserOf(userAgent: String): PersistBrowser = when {
    Regex("iPhone|iPad|iPod").containsMatchIn(userAgent) -> PersistBrowser.IOS
    userAgent.contains("Firefox/") -> PersistBrowser.FIREFOX
    Regex("Chrome/|Chromium/|Edg/").containsMatchIn(userAgent) -> PersistBrowser.CHROMIUM
    else -> PersistBrowser.OTHER
}
