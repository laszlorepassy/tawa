package hu.repassylaszlo.tawa.tracking

import kotlinx.datetime.LocalDate

/** The owner's words about one answered time; a blank [text] takes them away. */
data class PracticeNote(val practiceId: Long, val date: LocalDate, val slotId: Long?, val text: String)
