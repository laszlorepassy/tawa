package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.domain.model.PracticeType

/** What rings the reminders at their time. */
interface ReminderAlarms {
    /** Whether alarms may be exact at present. */
    fun canScheduleExactAlarms(): Boolean

    /** Arms [occurrenceId]'s alarm; `true` when it is exact, `false` when it may come late. */
    fun schedule(occurrenceId: Long, atEpochMilli: Long): Boolean

    /** Takes back [occurrenceId]'s alarm and what it has put on screen, whichever there is. */
    fun cancel(occurrenceId: Long)
}

/** What a reminder shows when it is due: a notification on Android, a small window on Windows. */
interface ReminderNotices {
    /** `false` when it could not be shown. */
    fun postReminder(
        occurrenceId: Long,
        practiceName: String,
        practiceType: PracticeType = PracticeType.TIMED,
    ): Boolean

    fun cancel(occurrenceId: Long)
}
