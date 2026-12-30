package hu.repassylaszlo.tawa.portability

/** A folder for backups. None of it throws: the folder may be gone, or no longer allowed. */
interface BackupFolder {
    /** Writes a whole file, and returns what [delete] knows it by; `null` if that failed. */
    suspend fun write(name: String, text: String): String?

    suspend fun delete(id: String)

    /** The names of the files in the folder, in no particular order; none where the platform cannot list them. */
    suspend fun list(): List<String> = emptyList()
}

/** The app's own copies, which it also reads back, for example to undo an import. */
interface OwnBackupFolder : BackupFolder {
    /** The oldest first, as their names begin alike and go on with the date. */
    fun names(): List<String>

    fun read(name: String): String?
}

/** Where backups can go on this device. */
interface BackupPlaces {
    /** In the app's own data, for the copies made before an import. */
    val own: OwnBackupFolder

    /**
     * Where the weekly backup goes until the user picks a folder or turns it off; `null` where there is no such place.
     */
    val standard: String? get() = null

    /** The folder picker gave this [address], or it is [standard]. */
    fun open(address: String): BackupFolder

    /** What the user knows the folder by. */
    suspend fun nameOf(address: String): String

    /** Asks the system to let the app write there from now on; [forget] gives that back. */
    suspend fun keep(address: String)

    suspend fun forget(address: String)
}
