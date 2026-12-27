package hu.repassylaszlo.tawa.web

import hu.repassylaszlo.tawa.reminding.SittingDisk

/** The prefix of the running sitting's texts in the local storage; each key is one text, as on the desktop. */
private const val SITTING_PREFIX = "tawa.sitting-"

/**
 * Where the running sitting is kept in the browser: one local-storage entry for each text, so that a reload or a
 * restart of the browser goes on with it. The clock is the wall clock, which the browser does not restart.
 */
class LocalStorageSittingDisk : SittingDisk {
    override val boot: Int = 0

    override fun read(key: String): String? = storedText(SITTING_PREFIX + key)

    override fun write(key: String, value: String?) {
        if (value == null) removeText(SITTING_PREFIX + key) else storeText(SITTING_PREFIX + key, value)
    }
}
