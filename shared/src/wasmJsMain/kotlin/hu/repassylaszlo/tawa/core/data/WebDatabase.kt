package hu.repassylaszlo.tawa.core.data

import androidx.room3.Room
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import org.w3c.dom.Worker

/**
 * The database of the browser: the same file and tables as on the other platforms, kept in the browser's private
 * storage by [worker], the SQLite worker of the `web` module. Only one page can open it at a time, see the web's
 * data lock.
 */
fun AppDatabase.Companion.open(worker: Worker): AppDatabase =
    Room.databaseBuilder<AppDatabase>(name = DATABASE_NAME)
        .setDriver(WebWorkerSQLiteDriver(worker))
        .addAllMigrations()
        .build()
