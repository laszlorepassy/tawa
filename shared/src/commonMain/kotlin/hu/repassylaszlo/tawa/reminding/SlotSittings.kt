package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.practice.PracticeRepository
import kotlinx.coroutines.flow.combine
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
        adoptLengths()
        val practice = practiceRepository.findById(practiceId) ?: return null
        val setups = settings.setups.first()
        return SittingPlan(
            minutes = practice.timerMinutes,
            name = practice.name,
            practiceId = practice.id,
            setup = setups.of(practice.setupKey),
        )
    }

    /** The length of the next sittings of the practice. */
    suspend fun setLength(practiceId: Long, minutes: Int) = practiceRepository.setTimerMinutes(practiceId, minutes)

    /** Whenever there is something to take over from an earlier version, from a backup of its too. */
    suspend fun adoptOldSetup() = combine(settings.setups, practiceRepository.observeAll()) { setups, _ -> setups }
        .collect {
            if (OPEN_SETUP_KEY in it.own) openPractice.adoptSetup(settings)
            adoptLengths()
        }

    /**
     * The length chosen on the page of a practice was once kept beside that of the practice: it becomes the
     * practice's. One whose practice is not here yet waits for it.
     */
    private suspend fun adoptLengths() {
        val setups = settings.setups.first()
        if (setups.own.none { it.value.minutes != null }) return
        val practices = practiceRepository.observeAll().first()
            .filter { setups.own[it.setupKey]?.minutes != null }
        if (practices.isEmpty()) return
        practices.forEach { practice -> setups.chosenLength(practice)?.let { setLength(practice.id, it) } }
        settings.forgetLengths(practices.map { it.setupKey }.toSet())
    }
}
