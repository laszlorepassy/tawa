package hu.repassylaszlo.tawa.tracking

internal const val MAX_MALAS_PER_ANSWER = 9999

/** The digits of [typed], as many as the largest number has. */
fun malaDigits(typed: String): String = typed.filter(Char::isDigit).take(MAX_MALAS_PER_ANSWER.toString().length)

/** The number of malas typed so far, or `null` while it is not a number that can be saved. */
fun parseMalaCount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..MAX_MALAS_PER_ANSWER }
