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
