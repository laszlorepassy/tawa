package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.practice.PracticeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The sittings begun at a reminder time, set up as their practice was last on the timer. */
class SlotSittings @Inject constructor(
    private val practiceRepository: PracticeRepository,
    private val openPractice: OpenPractice,
    private val settings: SittingSettingsStore,
) {
    /** A length given for the time itself comes first. `null` if the practice was deleted. */
    suspend fun plan(slot: SittingSlot): SittingPlan? {
        val practice = practiceRepository.findById(slot.practiceId) ?: return null
        val key = if (openPractice.find()?.id == practice.id) OPEN_SETUP_KEY else practice.setupKey
        val setups = settings.setups.first()
        val ofSlot = practiceRepository.findSlotsFor(practice.id).find { it.id == slot.slotId }?.timerMinutes
        return SittingPlan(
            minutes = ofSlot ?: setups.minutesOf(key, practice.timerMinutes) ?: practice.timerMinutes,
            name = practice.name,
            slot = slot,
            setup = setups.of(key),
        )
    }
}
