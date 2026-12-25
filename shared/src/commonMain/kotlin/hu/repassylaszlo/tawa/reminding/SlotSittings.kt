package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.practice.PracticeRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The sittings of the practices, set up as their practice was last on its page. */
class SlotSittings @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val openPractice: OpenPractice,
    private val settings: SittingSettingsStore,
) {
    /** One begun at a reminder time: a length given for the time itself comes first. `null` for a deleted practice. */
    suspend fun plan(slot: SittingSlot): SittingPlan? {
        val ofSlot = practiceRepository.findSlotsFor(slot.practiceId).find { it.id == slot.slotId }?.timerMinutes
        return plan(slot.practiceId)?.let { it.copy(minutes = ofSlot ?: it.minutes, slot = slot) }
    }

    /** One begun on the page of the practice. */
    suspend fun plan(practiceId: Long): SittingPlan? {
        openPractice.adoptSetup(settings)
        val practice = practiceRepository.findById(practiceId) ?: return null
        val setups = settings.setups.first()
        return SittingPlan(
            minutes = setups.lengthOf(practice),
            name = practice.name,
            practiceId = practice.id,
            setup = setups.of(practice.setupKey),
        )
    }

    /** Whenever there is something to take over from an earlier version. */
    suspend fun adoptOldSetup() = settings.setups
        .collect { if (OPEN_SETUP_KEY in it.own) openPractice.adoptSetup(settings) }
}
