package hu.repassylaszlo.tawa.update

/** What a look for a newer version found. */
enum class UpdateFound { LATEST, NEWER, FAILED }

/** The update of an app that the browser keeps: it has no builds to compare, its service worker knows. */
interface PageUpdate {
    suspend fun look(): UpdateFound

    /** Takes the newer version a look found; the page loads again. */
    fun apply()
}

/** `null` outside the browser. */
expect fun pageUpdate(): PageUpdate?
