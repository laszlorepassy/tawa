package hu.repassylaszlo.tawa.core.data

import android.content.Context
import androidx.room3.Room

/** The app's database file [name], or the default one. Without a driver, Room uses the SQLite of the phone. */
fun AppDatabase.Companion.open(context: Context, name: String = DATABASE_NAME): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, name).addAllMigrations().build()
