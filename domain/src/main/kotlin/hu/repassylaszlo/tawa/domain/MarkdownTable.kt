package hu.repassylaszlo.tawa.domain

internal const val MARKDOWN_TICK = "\u2713"
internal const val MARKDOWN_SEPARATOR = " \u00b7 "

/** A Markdown table. A `|` in a practice's name must not start a new cell. */
internal fun markdownTable(header: List<String>, rows: List<List<String>>): String =
    (listOf(header, header.map { "---" }) + rows).joinToString("\n") { cells ->
        cells.joinToString(" | ", "| ", " |") { it.replace("|", "\\|") }
    }
