package hu.repassylaszlo.tawa.core.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

/** The database in [file]. Windows has no SQLite of its own, so the app brings one. */
fun AppDatabase.Companion.open(file: File): AppDatabase =
    Room.databaseBuilder<AppDatabase>(name = file.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .addAllMigrations()
        .build()
