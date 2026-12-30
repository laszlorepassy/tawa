@file:Suppress("TooManyFunctions") // Small text helpers that belong together.

package hu.repassylaszlo.tawa.tracking

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import hu.repassylaszlo.tawa.core.ui.appLocale
import hu.repassylaszlo.tawa.core.ui.text.AppLocale
import hu.repassylaszlo.tawa.core.ui.text.Plural
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.groupedNumber
import hu.repassylaszlo.tawa.core.ui.text.pluralStringResource
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.domain.model.MIN_DAILY_GOAL
import hu.repassylaszlo.tawa.domain.model.Practice

/** "3 malas". */
@Composable
fun malasText(malas: Int): String =
    pluralStringResource(Plural.mantras_malas, malas, rememberNumberFormat().format(malas))

/** One mala a day is what every mantra begins with, and says nothing as a goal. */
val Practice.malaGoal: Int? get() = goal.target.takeIf { it > MIN_DAILY_GOAL }

/** "3 / 12 malas", or without a [goal] "3 malas". */
@Composable
fun malasOfGoalText(malas: Int, goal: Int?): String =
    if (goal == null) malasText(malas) else stringResource(Str.mantras_malas_of_goal, malas, goal)

/** "Today: 3 malas", or with a daily [goal] "Today: 3 / 12 malas". */
@Composable
fun mantraTodayText(today: Int, goal: Int?): String = stringResource(Str.mantra_today, malasOfGoalText(today, goal))

/** "In all: 10 malas (1,080 mantras)"; with a total goal the mantras are "1,080 / 111,111". */
@Composable
fun mantraTotalText(mantra: MantraStats): String {
    val numbers = rememberNumberFormat()
    val count = numbers.format(mantra.mantras)
    val ofGoal = mantra.mantraGoal?.let { "$count / ${numbers.format(it)}" } ?: count
    return stringResource(Str.mantra_total, malasText(mantra.total), ofGoal)
}

/** Both, one after the other. */
@Composable
fun mantraSummary(mantra: MantraStats, dailyGoal: Int?): String =
    "${mantraTodayText(mantra.today, dailyGoal)}. ${mantraTotalText(mantra)}"

/** What there is of the mala being counted, in a sentence. */
@Composable
fun looseSentence(mantra: MantraStats): String {
    val count = mantra.looseMantras
    val done = rememberNumberFormat().format(count)
    val goal = MANTRAS_PER_MALA
    return when {
        count == 0 -> stringResource(Str.count_total_none_of_goal, outOf(goal))
        count < goal -> stringResource(Str.count_total_of_goal, done, outOf(goal))
        count == goal -> stringResource(Str.count_total_goal, withArticle(goal))
        else -> stringResource(Str.count_total_over_goal, done, rememberNumberFormat().format(goal))
    }
}

/** The number with the ending its language puts after it for "out of", which in Hungarian follows its last vowel. */
@Composable
private fun outOf(number: Int): String {
    val text = rememberNumberFormat().format(number)
    return stringResource(if (endsWithBackVowel(number)) Str.number_out_of_back else Str.number_out_of, text)
}

/** Whether the Hungarian name of a [number] above zero ends like "három", "húsz", "száz" or "millió", not like "öt". */
internal fun endsWithBackVowel(number: Int): Boolean {
    val digits = number.toString()
    val zeros = digits.takeLastWhile { it == '0' }.length
    val last = digits[digits.length - 1 - zeros]
    return when (zeros) {
        0 -> last in "368"
        1 -> last in "2368"
        2 -> true
        // "ezer", then "millió" and "milliárd".
        else -> zeros >= DIGITS_IN_GROUP * 2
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

/** Writes whole numbers with their digits in groups. */
class NumberWriter(private val locale: AppLocale) {
    fun format(number: Long): String = groupedNumber(number, locale)

    fun format(number: Int): String = format(number.toLong())
}

@Composable
fun rememberNumberFormat(): NumberWriter {
    val locale = appLocale()
    return remember(locale) { NumberWriter(locale) }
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
