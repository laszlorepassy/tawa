package hu.repassylaszlo.tawa.core.ui

/** A text that the app carries with it, such as a licence; `null` if it is not there. */
internal expect fun bundledText(path: String): String?
