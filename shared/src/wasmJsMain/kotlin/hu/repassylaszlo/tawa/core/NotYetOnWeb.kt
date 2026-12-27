package hu.repassylaszlo.tawa.core

/** For the browser parts that are not written yet; the message names the piece. Replaced in steps 3b and 3c. */
internal fun notYetOnWeb(piece: String): Nothing =
    throw UnsupportedOperationException("$piece is not implemented for the web yet (step 3b/3c)")
