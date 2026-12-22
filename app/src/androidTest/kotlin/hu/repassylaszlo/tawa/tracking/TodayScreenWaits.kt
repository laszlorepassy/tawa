package hu.repassylaszlo.tawa.tracking

import hu.repassylaszlo.tawa.domain.model.EntryStatus
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

private const val ROOM_EMISSION_TIMEOUT_MS = 5_000L

/** Suspends until [TodayViewModel.uiState] satisfies [predicate], and returns that state. */
internal suspend fun TodayViewModel.awaitState(
    expectation: String,
    predicate: (TodayUiState) -> Boolean,
): TodayUiState =
    try {
        withTimeout(ROOM_EMISSION_TIMEOUT_MS) { uiState.first(predicate) }
    } catch (timeout: TimeoutCancellationException) {
        throw AssertionError(
            "Today's state never became $expectation within ${ROOM_EMISSION_TIMEOUT_MS}ms. It is " +
                "still ${uiState.value.describe()}. This is Room's emission, not the composition: " +
                "if the state is empty, the seed published a practice the screen cannot build a row " +
                "from — see PracticeRepositoryTestFixture.seedPracticeWithEnabledSlot. Raising this " +
                "bound has been tried and measured useless.",
            timeout,
        )
    }

/** Waits for exactly [rows] practice rows to reach the screen's state. */
internal suspend fun TodayViewModel.awaitRows(rows: Int): TodayUiState =
    awaitState("$rows practice row(s)") { it.rows.size == rows }

/** Waits for one practice row with [slots] slots. */
internal suspend fun TodayViewModel.awaitOneRowWithSlots(slots: Int): TodayUiState =
    awaitState("one practice row with $slots slots") { it.rows.singleOrNull()?.slots?.size == slots }

/** Waits for the answer to come back through Room. */
internal suspend fun TodayViewModel.awaitSlotStatus(
    slotIndex: Int,
    status: EntryStatus,
): TodayUiState = awaitState("slot $slotIndex reading $status") { state ->
    state.rows.singleOrNull()?.slots?.getOrNull(slotIndex)?.status == status
}

private fun TodayUiState.describe(): String =
    if (rows.isEmpty()) {
        "empty (no practice row has ever reached it)"
    } else {
        rows.joinToString(prefix = "rows=[", postfix = "]") { row ->
            "${row.practiceName}:${row.slots.map { it.status }}"
        }
    }
