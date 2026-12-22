package hu.repassylaszlo.tawa.scheduling

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import javax.inject.Inject
import kotlinx.coroutines.launch

class ReplanOnResumeObserver @Inject constructor(
    private val occurrencePlanner: OccurrencePlanner,
) : DefaultLifecycleObserver {
    /** Plans the reminders again whenever the app comes to the front. */
    override fun onResume(owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            occurrencePlanner.replanAll()
        }
    }
}
