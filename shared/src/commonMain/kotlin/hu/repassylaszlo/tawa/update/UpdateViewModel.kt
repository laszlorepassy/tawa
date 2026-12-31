package hu.repassylaszlo.tawa.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hu.repassylaszlo.tawa.domain.AppBuild
import hu.repassylaszlo.tawa.domain.UpdateCheck
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notice about a new version, and its switch in Settings. */
class UpdateViewModel(
    private val updates: Updates,
    private val selfUpdate: SelfUpdate,
) : ViewModel() {
    val check: StateFlow<UpdateCheck> = updates.check.stateIn(viewModelScope, SharingStarted.Eagerly, UpdateCheck())
    val step: StateFlow<UpdateStep> =
        selfUpdate.step.stateIn(viewModelScope, SharingStarted.Eagerly, UpdateStep.BY_HAND)
    val isAllowed: StateFlow<Boolean> = selfUpdate.isAllowed
    val canInstall: Boolean get() = selfUpdate.isAvailable
    val reopens: Boolean get() = selfUpdate.reopens

    fun look(installed: AppBuild?) {
        selfUpdate.refreshAllowed()
        viewModelScope.launch {
            updates.look(installed)
            selfUpdate.prepare(installed)
        }
    }

    /** Asks for the latest release at once, and says how the [installed] build compares to it. */
    suspend fun lookNow(installed: AppBuild?): UpdateFound {
        if (installed == null || !updates.refresh(installed)) return UpdateFound.FAILED
        val latest = updates.check.first().latest
        if (latest == null || !latest.isNewerThan(installed)) return UpdateFound.LATEST
        selfUpdate.refreshAllowed()
        return UpdateFound.NEWER
    }

    fun install(installed: AppBuild?) {
        viewModelScope.launch { selfUpdate.installNow(installed) }
    }

    /** Without the system's permission it stays off, so that is asked for too. */
    fun setAutomatic(isAutomatic: Boolean) {
        viewModelScope.launch { updates.setAutomatic(isAutomatic) }
        if (isAutomatic && !isAllowed.value) selfUpdate.askToAllow()
    }

    fun setOn(isOn: Boolean) {
        viewModelScope.launch { updates.setOn(isOn) }
    }

    fun dismiss(build: AppBuild) {
        viewModelScope.launch { updates.dismiss(build) }
    }
}
