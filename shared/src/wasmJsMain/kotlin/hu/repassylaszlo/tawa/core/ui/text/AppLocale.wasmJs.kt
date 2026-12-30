@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter", "TooManyFunctions") // detekt does not see parameters used in js() bodies.

package hu.repassylaszlo.tawa.core.ui.text

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlinx.datetime.DayOfWeek

// The browser's Intl API writes the dates, the names and the numbers, as Java and Android do on the other platforms.
// Each call makes its formatter anew; the lists of the app are short, so that is fast enough.

actual fun localizedDateFormat(skeleton: String, locale: AppLocale): DateWriter = DateWriter { date ->
    formatBySkeleton(locale.tag, skeleton, date.year, date.month.ordinal + 1, date.day)
}

actual fun datePattern(pattern: String, locale: AppLocale): DateWriter = DateWriter { date ->
    formatByPattern(locale.tag, pattern, date.year, date.month.ordinal + 1, date.day)
}

actual fun nameOfDay(day: DayOfWeek, length: NameLength, locale: AppLocale): String {
    val style = when (length) {
        NameLength.FULL -> "long"
        NameLength.SHORT -> "short"
        NameLength.NARROW -> "narrow"
    }
    // The enum starts with Monday, so the ordinal plus one is the ISO number of the day.
    return weekdayName(locale.tag, style, day.ordinal + 1)
}

actual fun halfOfDay(isAfternoon: Boolean, locale: AppLocale): String = dayPeriod(locale.tag, isAfternoon)

actual fun groupedNumber(number: Long, locale: AppLocale): String = groupDigits(locale.tag, number.toDouble())

actual fun nameOrder(locale: AppLocale): Comparator<String> {
    val collator = collatorFor(locale.tag)
    return Comparator { a, b -> compareWith(collator, a, b) }
}

/** The fields of a skeleton such as `yMMMMEEEEd`, in the order the language writes them (Intl orders them itself). */
private fun formatBySkeleton(tag: String, skeleton: String, year: Int, month: Int, day: Int): String = js(
    """(() => {
        const count = letter => [...skeleton].filter(c => c === letter).length;
        const options = {};
        if (count('y')) options.year = count('y') === 2 ? '2-digit' : 'numeric';
        const months = count('M');
        if (months) options.month = months === 1 ? 'numeric' : months === 2 ? '2-digit' : months === 3 ? 'short' : 'long';
        if (count('d')) options.day = count('d') === 2 ? '2-digit' : 'numeric';
        const weekdays = count('E');
        if (weekdays) options.weekday = weekdays >= 5 ? 'narrow' : weekdays === 4 ? 'long' : 'short';
        return new Intl.DateTimeFormat(tag, options).format(new Date(year, month - 1, day, 12));
    })()""",
)

/**
 * A Java pattern such as `yyyy. MMMM d.`: each field is written by its own formatter, the other text stays as it is,
 * and `'...'` quotes text. Only the letters of dates are read: y, M (or L), d and E.
 */
private fun formatByPattern(tag: String, pattern: String, year: Int, month: Int, day: Int): String = js(
    """(() => {
        const date = new Date(year, month - 1, day, 12);
        const field = (letter, length) => {
            const options = {};
            if (letter === 'y') options.year = length === 2 ? '2-digit' : 'numeric';
            if (letter === 'M' || letter === 'L') options.month = length === 1 ? 'numeric' : length === 2 ? '2-digit' : length === 3 ? 'short' : 'long';
            if (letter === 'd') options.day = length === 2 ? '2-digit' : 'numeric';
            if (letter === 'E') options.weekday = length >= 5 ? 'narrow' : length === 4 ? 'long' : 'short';
            return new Intl.DateTimeFormat(tag, options).format(date);
        };
        return pattern.replace(/'([^']*)'|([yMLdE])\2*|[^yMLdE']+/g, (token, quoted, letter) => {
            if (quoted !== undefined) return quoted;
            if (letter === undefined) return token;
            return field(letter, token.length);
        });
    })()""",
)

/** The name of a weekday, `style` being `long`, `short` or `narrow`; 1 January 2024 was a Monday. */
private fun weekdayName(tag: String, style: String, isoDay: Int): String = js(
    "new Intl.DateTimeFormat(tag, { weekday: style }).format(new Date(2024, 0, isoDay, 12))",
)

private fun dayPeriod(tag: String, isAfternoon: Boolean): String = js(
    """(() => {
        const parts = new Intl.DateTimeFormat(tag, { hour: 'numeric', hour12: true })
            .formatToParts(new Date(2024, 0, 1, isAfternoon ? 21 : 9));
        return parts.find(part => part.type === 'dayPeriod')?.value ?? '';
    })()""",
)

private fun groupDigits(tag: String, number: Double): String =
    js("new Intl.NumberFormat(tag, { useGrouping: true }).format(number)")

private fun collatorFor(tag: String): JsAny = js("new Intl.Collator(tag)")

private fun compareWith(collator: JsAny, a: String, b: String): Int = js("collator.compare(a, b)")
