package hu.repassylaszlo.tawa.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import hu.repassylaszlo.tawa.core.ui.component.ScreenTopBar
import hu.repassylaszlo.tawa.core.ui.icons.TawaIcons
import hu.repassylaszlo.tawa.core.ui.platform.BackHandler
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.stringResource
import hu.repassylaszlo.tawa.core.ui.theme.Spacing

/** The licence of the app and those of what it is built on: the files of the repository, which the build puts in. */
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val paragraphs = remember {
        listOf("NOTICE.md", "LICENSE", "THIRD_PARTY_NOTICES.md").flatMap { paragraphsOf(licenceFile(it)) }
    }
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = { Text(stringResource(Str.about_licences)) },
                navigationIcon = TawaIcons.Close,
                navigationLabel = stringResource(Str.action_back),
                onNavigate = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            items(paragraphs) { paragraph ->
                if (paragraph.isHeading) {
                    Text(
                        paragraph.text,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                } else {
                    Text(paragraph.text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

internal data class Paragraph(val text: String, val isHeading: Boolean)

internal fun licenceFile(name: String): String =
    checkNotNull(Paragraph::class.java.getResourceAsStream("/tawa/$name")) { "$name is not in the app" }
        .bufferedReader().use { it.readText() }

/** The paragraphs of a Markdown file, with its lines joined: they are too long for a phone. */
internal fun paragraphsOf(markdown: String): List<Paragraph> =
    // Every second part is a licence text, between two fences.
    markdown.replace("\r\n", "\n").split(FENCE).flatMapIndexed { index, part ->
        part.split(BLANK_LINES).filter { it.isNotBlank() }.map { paragraph ->
            val isHeading = index % 2 == 0 && paragraph.startsWith("#")
            val text = paragraph.trim().replace(LINE_BREAK, " ").replace(LINK, "$1 ($2)")
            Paragraph(if (isHeading) text.trimStart('#', ' ') else text, isHeading)
        }
    }

private val FENCE = Regex("^```$", RegexOption.MULTILINE)
private val BLANK_LINES = Regex("\n\\s*\n")

/** Not the one before a list item or a copyright line. */
private val LINE_BREAK = Regex("\\s*\n(?!\\s*([-*#] |Copyright))\\s*")
private val LINK = Regex("\\[([^\\]]+)]\\((http[^)]+)\\)")
