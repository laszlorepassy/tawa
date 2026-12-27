package hu.repassylaszlo.tawa.reminding

import android.content.Intent

/** The extras of the reminder intents. */
object ActionIntentContract {
    /** The id of a reminder occurrence, in the intents of the notifications and of the alarms. */
    const val EXTRA_OCCURRENCE_ID = "occurrenceId"

    /** What is read where there is no such id. */
    const val NO_OCCURRENCE_ID = -1L
}

/** The [ActionIntentContract.EXTRA_OCCURRENCE_ID] of an intent, or [ActionIntentContract.NO_OCCURRENCE_ID]. */
val Intent.occurrenceId: Long
    get() = getLongExtra(ActionIntentContract.EXTRA_OCCURRENCE_ID, ActionIntentContract.NO_OCCURRENCE_ID)
