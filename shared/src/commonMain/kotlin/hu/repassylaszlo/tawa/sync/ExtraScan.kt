package hu.repassylaszlo.tawa.sync

import hu.repassylaszlo.tawa.core.addTo
import hu.repassylaszlo.tawa.core.data.dao.isMalaDay
import hu.repassylaszlo.tawa.core.data.entity.EntryEntity
import hu.repassylaszlo.tawa.domain.model.EntryStatus

/** The part of [Journal.scan] about the entries that answer no reminder time. */
internal class ExtraScan(private val draft: JournalDraft, before: Journal, private val device: String) {
    private val items = draft.items
    private val known = before.localIds.filterKeys { it.kind == SyncKind.EXTRA }.entries
        .associate { (key, slotId) -> Triple(key.practice, items[key]?.entry?.date, slotId) to key }
    private val added = mutableListOf<Pair<String, EntryEntity>>()
    private val malas = mutableMapOf<MalaDayKey, Int>()

    fun read(practice: String, row: EntryEntity) {
        val key = known[Triple(practice, row.date, row.slotId)]
        when {
            row.isMalaDay -> malas.addTo(MalaDayKey(practice, row.date), row.value ?: 0)
            key == null -> added += practice to row
            else -> write(key, row)
        }
    }

    /** After all rows were read. [answers] are the reminder times that still have one, [slots] those that exist. */
    fun finish(answers: Set<SyncKey>, slots: Set<SyncKey>) {
        added.forEach { (practice, row) ->
            val content = row.toContent()
            write(formerAnswer(practice, content, answers) ?: newExtraKey(practice, content), row)
        }
        moveMalas(answers, slots)
        val shown = items.malaDays()
        (shown.keys + malas.keys).forEach { day ->
            val more = (malas[day] ?: 0) - (shown[day] ?: 0)
            if (more != 0) {
                val key = dayKey(day.practice, day.date, device)
                draft.count(key, items[key].amount + more)
            }
        }
    }

    private fun write(key: SyncKey, row: EntryEntity) {
        draft.localIds[key] = row.slotId
        draft.recordEntry(key, row)
    }

    /** `PracticeRepository.deleteSlot` makes extras of the answers. */
    private fun formerAnswer(practice: String, content: EntryContent, answers: Set<SyncKey>): SyncKey? =
        items.ofKind(SyncKind.ANSWER, practice).firstOrNull {
            it.key !in answers && it.entry?.value == null &&
                it.entry?.date == content.date && it.entry?.answeredAt == content.answeredAt
        }?.let { formerAnswerKey(it.key) }?.takeIf { it !in items }

    /** It also adds the malas of the answers to the day, which other devices do too, so these have a common name. */
    private fun moveMalas(answers: Set<SyncKey>, slots: Set<SyncKey>) {
        items.ofKind(SyncKind.ANSWER).filter {
            it.key !in answers && it.key.answeredSlot != NO_SLOT_UID &&
                SyncKey(SyncKind.SLOT, it.key.practice, it.key.answeredSlot) !in slots &&
                it.entry?.value != null && it.entry?.status == EntryStatus.COMPLETED.name
        }.forEach { items.offer(it.copy(key = formerAnswerKey(it.key))) }
    }

    private fun newExtraKey(practice: String, content: EntryContent): SyncKey =
        generateSequence(0) { it + 1 }.map { extraKey(practice, content, it) }.first { it !in items }
}
