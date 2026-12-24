package hu.repassylaszlo.tawa.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import hu.repassylaszlo.tawa.core.ui.platform.installedBuild
import hu.repassylaszlo.tawa.domain.buildOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstalledBuildTest {
    /** Only publish.py gives a build time, so this one has a version alone. */
    @Test
    fun aBuildFromTheSourceHasItsVersionAndNoTime() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        assertNotNull(context.installedBuild())
        assertEquals(buildOf(version), context.installedBuild())
    }
}
