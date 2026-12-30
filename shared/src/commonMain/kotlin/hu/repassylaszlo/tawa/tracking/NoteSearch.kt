package hu.repassylaszlo.tawa.tracking

import kotlinx.datetime.LocalDate

/** The letters of Hungarian and of the usual transliterations, each with its plain one below it. */
private const val ACCENTED = "áàâäāéèêëēíìîïīóòôöőōúùûüűūñṅṇṃḥśṣṭḍṛ"
private const val PLAIN = "aaaaaeeeeeiiiiioooooouuuuuunnnmhsstdr"

/** So that what is typed without accents, or in small letters, is found too. */
private fun String.folded() = lowercase().map(::plain).joinToString("")

private fun plain(letter: Char): Char {
    val at = ACCENTED.indexOf(letter)
    return if (at < 0) letter else PLAIN[at]
}

/** What was written about one sitting, with its day and practice. */
data class SittingNote(val date: LocalDate, val practice: PracticeOfDay, val slotId: Long, val text: String)

/**
 * The notes in the order of the days, which is newest first. Only those are kept whose text or practice name has
 * [query] in it, with or without accents, in small or capital letters; a blank [query] keeps all of them.
 */
fun List<PracticeDay>.sittingNotes(query: String = ""): List<SittingNote> {
    val sought = query.trim().folded()
    val all = flatMap { day ->
        day.practices.flatMap { practice ->
            practice.sittings.mapNotNull { sitting ->
                sitting.note?.takeIf { it.isNotBlank() }?.let { SittingNote(day.date, practice, sitting.slotId, it) }
            }
        }
    }
    return all.filter {
        sought in it.text.folded() || sought in it.practice.name.folded()
    }
}
