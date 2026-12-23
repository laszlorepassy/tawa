package hu.repassylaszlo.tawa.core.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import javax.inject.Inject
import javax.inject.Provider

/** Makes the shared ViewModels, which cannot have Hilt's own annotation, from `ViewModelModule`. */
class HiltViewModelFactory @Inject constructor(
    private val providers: Map<Class<*>, @JvmSuppressWildcards Provider<ViewModel>>,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val provider = requireNotNull(providers[modelClass]) { "$modelClass is not in ViewModelModule" }
        return checkNotNull(modelClass.cast(provider.get()))
    }
}
