package hu.repassylaszlo.tawa.reminding

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.inTransaction
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.theme.PracticeColor
import hu.repassylaszlo.tawa.domain.model.Practice
import hu.repassylaszlo.tawa.domain.model.PracticeType
import hu.repassylaszlo.tawa.practice.PracticeRepository
import hu.repassylaszlo.tawa.sync.findOpenPracticeRow
import hu.repassylaszlo.tawa.sync.nameOpenPractice
import javax.inject.Inject

/**
 * The practice the open sittings are recorded to, those begun without choosing one. It is added when the first of them
 * ends, and is like any other from then on: it can be renamed, archived or deleted.
 */
class OpenPractice @Inject constructor(
    private val store: SittingStore,
    private val practiceRepository: PracticeRepository,
    private val database: AppDatabase,
    private val timeProvider: TimeProvider,
    private val texts: TextSource,
) {
    /**
     * An archived one too; `null` before the first open sitting, or if it was deleted. Its row is remembered, so a new
     * name does not hide it; its name counts, in any language, where the row is not known, as after a restored backup.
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

    /** The id of the practice, added if there is none. An archived one comes back, or the sitting would be hidden. */
    suspend fun findOrAdd(): Long = database.inTransaction {
        val found = find()
        if (found?.archived == true) practiceRepository.setArchived(found.id, false)
        found?.id ?: add()
    }

    private suspend fun add(): Long {
        val practice = Practice(
            id = 0,
            name = texts.current().get(Str.timer_open_practice),
            colorArgb = PracticeColor.GREY.argb,
            notes = null,
            archived = false,
            archivedAt = null,
            createdAt = timeProvider.now(),
            practiceType = PracticeType.TIMED,
        )
        val id = practiceRepository.create(practice)
        database.practiceDao().findById(id)?.let { database.syncDao().nameOpenPractice(it) }
        store.openPracticeId = id
        return id
    }
}
