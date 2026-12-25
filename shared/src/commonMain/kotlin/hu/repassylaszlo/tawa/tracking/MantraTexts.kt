package hu.repassylaszlo.tawa.tracking

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.Practice
import java.text.NumberFormat

/** "3 malas". */
@Composable
fun malasText(malas: Int): String =
    pluralStringResource(Plural.mantras_malas, malas, rememberNumberFormat().format(malas))

/** One mala a day is what every mantra begins with, and says nothing as a goal. */
val Practice.malaGoal: Int? get() = dailyGoal.takeIf { it > MIN_DAILY_GOAL }

/** "3 / 12 malas", or without a [goal] "3 malas". */
@Composable
fun malasOfGoalText(malas: Int, goal: Int?): String =
    if (goal == null) malasText(malas) else stringResource(Str.mantras_malas_of_goal, malas, goal)

/** How many there are of the mantras to be said, only as two numbers: neither what is left nor by when. */
@Composable
fun mantrasOfGoalText(mantras: Long, goal: Int): String {
    val numbers = rememberNumberFormat()
    return stringResource(Str.mantras_of_goal, numbers.format(mantras), numbers.format(goal))
}

/** What there is of the malas of today against the [goal], in a sentence. */
@Composable
fun malasTodaySentence(malas: Int, goal: Int?): String = when {
    goal == null && malas == 0 -> stringResource(Str.mantra_today_none)
    goal == null -> stringResource(Str.mantra_today, malasText(malas))
    malas == 0 -> stringResource(Str.mantra_today_none_of_goal, withArticle(goal))
    malas < goal -> stringResource(Str.mantra_today_of_goal, malas, withArticle(goal))
    malas == goal -> stringResource(Str.mantra_today_goal, withArticle(goal))
    else -> stringResource(Str.mantra_today_over_goal, malasText(malas), goal)
}

/** What there is of all the mantras against the [goal], in a sentence. */
@Composable
fun mantrasTotalSentence(mantras: Long, goal: Int?): String {
    val numbers = rememberNumberFormat()
    val done = numbers.format(mantras)
    return when {
        goal == null && mantras == 0L -> stringResource(Str.mantra_total_none)
        goal == null -> stringResource(Str.mantra_total, done)
        mantras == 0L -> stringResource(Str.mantra_total_none_of_goal, numbers.format(goal))
        mantras < goal -> stringResource(Str.mantra_total_of_goal, done, numbers.format(goal))
        mantras == goal.toLong() -> stringResource(Str.mantra_total_goal, withArticle(goal))
        else -> stringResource(Str.mantra_total_over_goal, done, numbers.format(goal))
    }
}

private const val DIGITS_IN_GROUP = 3

/**
 * The number with the article its language puts before it. In Hungarian that depends on how the number is said: "az"
 * before the ones that begin with "öt", "egy" or "ezer".
 */
@Composable
private fun withArticle(number: Int): String {
    val digits = number.toString()
    val beginsWithVowel = when (digits.first()) {
        '5' -> true
        '1' -> digits.length % DIGITS_IN_GROUP == 1
        else -> false
    }
    val text = rememberNumberFormat().format(number)
    return stringResource(if (beginsWithVowel) Str.number_the_vowel else Str.number_the, text)
}

@Composable
fun rememberNumberFormat(): NumberFormat {
    val locale = appLocale()
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}

@Composable
fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
