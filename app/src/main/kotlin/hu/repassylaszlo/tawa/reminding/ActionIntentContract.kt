package hu.repassylaszlo.tawa.reminding

import android.content.Intent

object ActionIntentContract {
    const val ACTION_RECEIVER_CLASS = "hu.repassylaszlo.tawa.reminding.ActionReceiver"

    const val ACTION_YES = "hu.repassylaszlo.tawa.action.YES"
    const val ACTION_NO = "hu.repassylaszlo.tawa.action.NO"

    /** Takes the notification down and leaves the reminder unanswered. */
    const val ACTION_LATER = "hu.repassylaszlo.tawa.action.LATER"

    /** The id of a reminder occurrence, in the intents of the notifications and of the alarms. */
    const val EXTRA_OCCURRENCE_ID = "occurrenceId"

    /** What is read where there is no such id. */
    const val NO_OCCURRENCE_ID = -1L
}

/** The [ActionIntentContract.EXTRA_OCCURRENCE_ID] of an intent, or [ActionIntentContract.NO_OCCURRENCE_ID]. */
val Intent.occurrenceId: Long
    get() = getLongExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, ActionIntentContract.NO_OCCURRENCE_ID)
