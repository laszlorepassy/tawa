package hu.repassylaszlo.tawa.portability

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Checks the merged manifest: a library could switch Auto Backup on again. */
@RunWith(AndroidJUnit4::class)
class AutoBackupDisabledInstrumentedTest {
    @Test
    fun theAppDoesNotAllowAutoBackup() {
        val info = InstrumentationRegistry.getInstrumentation().targetContext.applicationInfo
        assertEquals(
            "FLAG_ALLOW_BACKUP is set on the merged manifest. Android Auto Backup will copy the " +
                "practice database to the user's Google Drive and restore it after an uninstall. " +
                "Data leaves this device only through DataPortabilityScreen's export.",
            0,
            info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP,
        )
    }
}
