package hu.repassylaszlo.tawa.reminding

/** The [Prayers.shown] of the general setup; any other scope is a [setupKey] or [FREE_SETUP_KEY]. */
const val GENERAL_SCOPE = ""

/**
 * What was chosen of the prayers, which the devices keep the same: which of them a sitting begins and ends with, by
 * scope, and the owner's wording of them. What nobody chose is not in it.
 */
data class Prayers(
    val shown: Map<Pair<String, SittingText>, Boolean> = emptyMap(),
    val wordings: Map<SittingText, String> = emptyMap(),
)
