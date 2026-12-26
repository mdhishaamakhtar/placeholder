package dev.placeholder.web.highlight

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.placeholder.web.escapeHtml
import kotlinx.browser.window
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** How many lines are read before checking whether the browser needs a turn, and how long until it does. */
private const val BATCH_LINES = 50
private const val SLICE_MS = 12.0

/**
 * Highlighted HTML, one fragment for each line, so each can wrap on its own and keep its line number. The source is
 * escaped, so the result is safe as innerHTML. Null when there's nothing to color it with. Long code is worked through
 * in slices, so the page keeps scrolling meanwhile.
 */
suspend fun highlightLines(
    content: String,
    language: String?,
): List<String>? {
    val grammar = Grammar.of(language, content) ?: return null
    val html = mutableListOf<String>()
    var state: GrammarState? = null
    var sliceStart = window.performance.now()
    for (batch in content.trimEnd('\n').lines().chunked(BATCH_LINES)) {
        val tokens = grammar.read(batch.joinToString("\n"), state)
        state = tokens.end
        tokens.lines.mapTo(html, ::toHtml)
        if (window.performance.now() - sliceStart > SLICE_MS) {
            delay(1.milliseconds)
            sliceStart = window.performance.now()
        }
    }
    return html
}

private fun toHtml(line: List<Token>): String =
    line.joinToString("") { token ->
        val text = escapeHtml(token.text)
        if (token.role == null) text else "<span class=\"${token.role.cssClass}\">$text</span>"
    }

/** [highlightLines] for the page: null until the colors are ready, so show the plain text meanwhile. */
@Composable
fun rememberHighlightedLines(
    content: String,
    language: String?,
): List<String>? {
    var lines by remember(content, language) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(content, language) { lines = highlightLines(content, language) }
    return lines
}
