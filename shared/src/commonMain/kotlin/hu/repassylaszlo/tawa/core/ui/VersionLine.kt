package hu.repassylaszlo.tawa.core.ui

private const val BRANCH_SIGN = "⎇"

/** Marks a build whose source had changes that are in no commit. */
private const val CHANGED_SIGN = "*"

/**
 * `2026-12-25 ⎇ main@8c88871`: the version, and the branch and the commit the app was built from. [builtFrom] is as
 * build_source.py writes it, with a `*` after the commit if there were changes since. Whichever is blank is left out.
 */
fun versionLine(version: String, builtFrom: String): String = listOfNotNull(
    version.ifBlank { null },
    builtFrom.ifBlank { null }?.let { "$BRANCH_SIGN $it" },
).joinToString(" ")

/** The commit of [builtFrom] on GitHub; `null` when it is not known. */
fun commitUrl(builtFrom: String): String? =
    builtFrom.substringAfterLast('@').removeSuffix(CHANGED_SIGN).ifBlank { null }?.let { "$REPOSITORY_URL/commit/$it" }
