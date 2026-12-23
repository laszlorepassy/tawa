package hu.repassylaszlo.tawa.reminding

enum class NotificationPermissionDecision {
    /** API 31-32, where notifications need no permission. */
    NOT_APPLICABLE,

    GRANTED,

    /** Not granted and never asked for: the dialog can be shown. */
    SHOULD_REQUEST,

    /** Not granted and asked for before: the system does not show the dialog again, only its settings are left. */
    BLOCKED,
}

/** Whether the system lets the app show its reminders. */
fun interface NotificationAccess {
    fun decide(hasRequestedBefore: Boolean): NotificationPermissionDecision
}
