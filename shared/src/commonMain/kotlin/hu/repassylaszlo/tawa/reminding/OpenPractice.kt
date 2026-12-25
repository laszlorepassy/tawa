package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.sync.findOpenPracticeRow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The practice an earlier version recorded its open sittings to, those begun without choosing one. None are begun any
 * more, and the practice is like any other; it is only looked for to finish what that version left behind.
 */
class OpenPractice @Inject constructor(
    private val store: SittingStore,
    private val practiceRepository: PracticeRepository,
    private val database: AppDatabase,
    private val texts: TextSource,
) {
    /**
     * An archived one too; `null` if there never was one, or if it was deleted. Its row is remembered, so a new name
     * does not hide it; its name counts, in any language, where the row is not known, as after a restored backup.
     */
    suspend fun find(): Practice? {
        val timed = database.practiceDao().findAllSnapshot().filter { it.practiceType == PracticeType.TIMED.name }
        val found = timed.find { it.id == store.openPracticeId }
            ?: database.syncDao().findOpenPracticeRow()?.let { row -> timed.find { it.id == row } }
            ?: byName(timed)
            ?: return null
        store.openPracticeId = found.id
        return practiceRepository.findById(found.id)
    }

    private fun byName(practices: List<PracticeEntity>): PracticeEntity? {
        val names = texts.everyLanguage().map { it.get(Str.timer_open_practice) }
        return practices.filter { it.name in names }.minByOrNull { it.archived }
    }

    /**
     * The setup of the open sittings becomes that of the practice itself, unless it has one by now. Not only once: an
     * older backup may bring it back.
     */
    suspend fun adoptSetup(settings: SittingSettingsStore) {
        if (OPEN_SETUP_KEY !in settings.setups.first().own) return
        find()?.let { settings.move(OPEN_SETUP_KEY, it.setupKey) }
    }
}
