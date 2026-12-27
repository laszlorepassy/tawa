package hu.repassylaszlo.tawa.update

/**
 * Keeps the downloaded files of the releases. The platform decides where and how; the paths are plain text, so that
 * the common code does not need to know what a file is. Its own errors are not thrown: a file that cannot be read or
 * written is `null`, or nothing at all.
 */
interface UpdateStorage {
    /** The path of the file if it is here and whole, otherwise `null`. */
    fun find(file: ReleaseFile): String?

    /**
     * Downloads [file] in place of any earlier one. The path, or `null` if that failed or it is not what the release
     * promises.
     */
    suspend fun fetch(file: ReleaseFile): String?

    /** Deletes every downloaded file. */
    fun clear()
}
