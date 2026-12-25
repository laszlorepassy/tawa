package hu.repassylaszlo.tawa.practice

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ViewModelTeardownCallSiteTest {
    @Test
    fun `no instrumented test builds a guarded ViewModel by bare constructor`() {
        val offenders = androidTestSources()
            .filterNot { source -> source.name in FACTORY_FILES }
            .flatMap { source -> findOffenders(source.readText(), source.name) }
        assertTrue(
            actual = offenders.isEmpty(),
            message = "These bare ViewModel constructors leak an eager `stateIn` collector past " +
                "`fixture.close()`. The collector then queries a closed database, and the throw " +
                "lands asynchronously in the shared instrumentation process, where it is blamed on " +
                "whichever unrelated test is running at the time. Build it through the fixture " +
                "instead — `fixture.todayViewModel()`, `fixture.practiceListViewModel()` or " +
                "`fixture.practiceEditorViewModel()` — so its scope is cancelled before the database " +
                "closes; for a ViewModel with no factory yet, wrap the construction directly in " +
                "`fixture.register(…)` or add a factory beside the others:" +
                offenders.joinToString(separator = "") { offender -> "\n  - $offender" },
        )
    }

    /** A scan that reads nothing would pass the test above. */
    @Test
    fun `the scan reaches the source tree it is meant to guard`() {
        val sources = androidTestSources()
        assertTrue(
            actual = sources.size >= MINIMUM_EXPECTED_SOURCE_FILES,
            message = "Scanned only ${sources.size} Kotlin files under ${androidTestSourceDirectory()}, " +
                "which cannot be the whole of :app's instrumented suite. The guard is reading the " +
                "wrong directory and is passing on nothing.",
        )
        val factoryCallSites = sources.sumOf { source ->
            FACTORY_CALL.findAll(blankOutCommentsAndStrings(source.readText())).count()
        }
        assertTrue(
            actual = factoryCallSites >= MINIMUM_EXPECTED_FACTORY_CALL_SITES,
            message = "Found $factoryCallSites fixture-factory call sites, but the suite has had at " +
                "least $MINIMUM_EXPECTED_FACTORY_CALL_SITES. Either " +
                "they were removed — in which case lower this floor deliberately — or the scanner " +
                "has stopped recognising call sites and is passing on nothing.",
        )
    }

    @Test
    fun `the offender rule exempts register and ignores comments`() {
        assertEquals(
            expected = listOf("Sample.kt:1 TodayViewModel(…)"),
            actual = findOffenders("val vm = TodayViewModel(repo)", "Sample.kt"),
        )
        assertEquals(
            expected = emptyList<String>(),
            actual = findOffenders("fixture.register(StatisticsViewModel(repo))", "Sample.kt"),
        )
        assertEquals(
            expected = emptyList<String>(),
            actual = findOffenders("// never write StatisticsViewModel(repo) here", "Sample.kt"),
            message = "A `//` comment naming the constructor is prose, not a call site.",
        )
        assertEquals(
            expected = emptyList<String>(),
            actual = findOffenders("/** Prefer the factory over StatisticsViewModel(repo). */", "Sample.kt"),
            message = "KDoc discussing these constructor shapes — as this very file's does — is prose.",
        )
    }


    /** Every bare construction of a [GUARDED_VIEW_MODELS] member in [source], as `file:line Name(…)`. */
    private fun findOffenders(source: String, label: String): List<String> {
        val code = blankOutCommentsAndStrings(source)
        return CONSTRUCTOR_CALL.findAll(code)
            .filterNot { match -> isDirectRegisterArgument(code, match.range.first) }
            .map { match -> "$label:${lineAt(code, match.range.first)} ${match.groupValues[1]}(…)" }
            .toList()
    }

    private fun isDirectRegisterArgument(code: String, matchStart: Int): Boolean =
        code.substring(0, matchStart).trimEnd().endsWith("register(")

    private fun lineAt(code: String, index: Int): Int =
        code.substring(0, index).count { char -> char == '\n' } + 1

    private fun androidTestSourceDirectory(): File {
        val configured = System.getProperty(ANDROID_TEST_SOURCE_DIR_PROPERTY)
        val directory = if (configured != null) File(configured) else File("src/androidTest/kotlin")
        assertTrue(
            actual = directory.isDirectory,
            message = "Cannot find :app's instrumented sources at ${directory.absolutePath}. The " +
                "guard reads them as text, so it needs the real directory; app/build.gradle.kts is " +
                "meant to hand it over as the `$ANDROID_TEST_SOURCE_DIR_PROPERTY` system property.",
        )
        return directory
    }

    private fun androidTestSources(): List<File> = androidTestSourceDirectory()
        .walkTopDown()
        .filter { file -> file.isFile && file.extension == "kt" }
        .toList()

    private companion object {
        /** Every ViewModel of the app. */
        val GUARDED_VIEW_MODELS = setOf(
            "TodayViewModel",
            "PracticesTodayViewModel",
            "PracticeListViewModel",
            "PracticeEditorViewModel",
            "MantrasViewModel",
            "StatisticsViewModel",
            "OnboardingViewModel",
            "DataPortabilityViewModel",
            "FirstRunGateViewModel",
        )

        /** The two files allowed to name these constructors: the fixture and the Today factory. */
        val FACTORY_FILES = setOf("PracticeRepositoryTestFixture.kt", "TodayViewModelTestFactory.kt")

        val CONSTRUCTOR_CALL =
            Regex("""(?<![A-Za-z0-9_.])(${GUARDED_VIEW_MODELS.joinToString(separator = "|")})\s*\(""")

        /** Fixture-factory call sites, counted to prove the scan reaches real code. */
        val FACTORY_CALL = Regex("""\.(todayViewModel|practiceListViewModel|practiceEditorViewModel)\s*\(""")

        /** Set by app/build.gradle.kts; the guard reads sources as text, so it needs a real path. */
        const val ANDROID_TEST_SOURCE_DIR_PROPERTY = "tawa.androidTestSourceDir"

        /** A floor, not a count. */
        const val MINIMUM_EXPECTED_SOURCE_FILES = 25

        const val MINIMUM_EXPECTED_FACTORY_CALL_SITES = 12

        /** Replaces every comment and string literal with spaces, preserving length so line numbers survive. */
        fun blankOutCommentsAndStrings(source: String): String {
            val out = StringBuilder(source)
            var index = 0
            while (index < source.length) {
                index = when {
                    source.startsWith("//", index) -> blank(out, source, index, source.lineEndAfter(index))
                    source.startsWith("/*", index) -> blank(out, source, index, source.blockCommentEndAfter(index))
                    source.startsWith("\"\"\"", index) -> blank(out, source, index, source.rawStringEndAfter(index))
                    source[index] in DELIMITERS ->
                        blank(out, source, index, source.delimitedEndAfter(index, source[index]))
                    else -> index + 1
                }
            }
            return out.toString()
        }

        /** Quote, character-literal and backtick-identifier delimiters, all closed on the same line. */
        const val DELIMITERS = "\"'`"

        /** Blanks `[from, until)`, keeping newlines so line numbering is unaffected. */
        fun blank(out: StringBuilder, source: String, from: Int, until: Int): Int {
            for (index in from until until) {
                if (source[index] != '\n') out[index] = ' '
            }
            return until
        }

        fun String.lineEndAfter(start: Int): Int = indexOf('\n', start).takeIf { end -> end >= 0 } ?: length

        /** Kotlin block comments nest, so this counts depth rather than stopping at the first close. */
        fun String.blockCommentEndAfter(start: Int): Int {
            var depth = 0
            var index = start
            while (index < length) {
                when {
                    startsWith("/*", index) -> {
                        depth++
                        index += 2
                    }
                    startsWith("*/", index) -> {
                        depth--
                        index += 2
                        if (depth == 0) return index
                    }
                    else -> index++
                }
            }
            return length
        }

        fun String.rawStringEndAfter(start: Int): Int {
            val close = indexOf("\"\"\"", start + 3)
            return if (close < 0) length else close + 3
        }

        fun String.delimitedEndAfter(start: Int, delimiter: Char): Int {
            var index = start + 1
            while (index < length && this[index] != '\n') {
                when (this[index]) {
                    '\\' -> index += 2
                    delimiter -> return index + 1
                    else -> index++
                }
            }
            return minOf(index, length)
        }
    }
}
