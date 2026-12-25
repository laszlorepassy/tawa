package hu.repassylaszlo.tawa.reminding

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hu.repassylaszlo.tawa.core.ui.platform.LocalViewModelFactory
import io.mockk.mockk
import java.io.File
import java.util.UUID

/** Lets [content] read how a sitting is set up, as it does in the app; the store is empty, in a file of its own. */
@Composable
internal fun WithSittingSettings(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext ?: LocalContext.current
    val factory = remember { sittingSettingsFactory(context) }
    CompositionLocalProvider(LocalViewModelFactory provides factory, content = content)
}

private fun sittingSettingsFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        val file = File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        SittingSettingsViewModel(
            SittingSettingsStore(PreferenceDataStoreFactory.create { file }),
            mockk<SoundPreview>(relaxed = true),
        )
    }
}
