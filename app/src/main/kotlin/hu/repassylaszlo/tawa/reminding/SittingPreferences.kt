package hu.repassylaszlo.tawa.reminding

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val PREFERENCES = "sitting"

/** The phone's [SittingDisk]. */
class SittingPreferences @Inject constructor(@ApplicationContext context: Context) : SittingDisk {
    private val stored: SharedPreferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override val boot: Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    override fun read(key: String): String? = stored.getString(key, null)

    override fun write(key: String, value: String?) = stored.edit(commit = true) {
        if (value == null) remove(key) else putString(key, value)
    }
}
