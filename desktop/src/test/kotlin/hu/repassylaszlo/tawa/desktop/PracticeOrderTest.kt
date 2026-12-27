package hu.repassylaszlo.tawa.desktop

import androidx.lifecycle.ViewModelProvider
import hu.repassylaszlo.tawa.core.ui.appViewModels
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first

/** The practices are in the order their owner gave them, whatever their type; a new one comes after those. */
class PracticeOrderTest : SyncDevices() {
    private suspend fun PracticeListViewModel.names(count: Int) =
        uiState.first { it.items.size == count }.items.map { it.practice.name }

    @Test
    fun `the arranged order is kept, and a new practice is the last`() = pair { one, _ ->
        // The list keeps running until its owner is cleared, so it is cleared before the database closes.
        val windows = appViewModels()
        try {
            one.add("Mani", type = "COUNT")
            one.add("Shiné")
            one.add("Jóga", type = "UNTIMED")
            val list = ViewModelProvider.create(windows, one.graph)[PracticeListViewModel::class]
            assertEquals(listOf("Jóga", "Mani", "Shiné"), list.names(3))
            val ids = one.practices().associate { it.name to it.id }
            list.arrange(listOf("Shiné", "Jóga", "Mani").map(ids::getValue))
            list.uiState.first { it.items.first().practice.name == "Shiné" }
            one.add("Csend")
            assertEquals(listOf("Shiné", "Jóga", "Mani", "Csend"), list.names(4))
        } finally {
            windows.viewModelStore.clear()
        }
    }
}
