package dev.placeholder.web.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.rememberPageContext
import com.varabyte.kobweb.navigation.Anchor
import dev.placeholder.shared.Languages
import dev.placeholder.shared.Paths
import dev.placeholder.shared.SnipDto
import dev.placeholder.shared.SnipKind
import dev.placeholder.web.Api
import dev.placeholder.web.Navigation
import dev.placeholder.web.components.CopyAction
import dev.placeholder.web.components.HtmlCode
import dev.placeholder.web.components.Load
import dev.placeholder.web.components.LoadedPage
import dev.placeholder.web.components.Loading
import dev.placeholder.web.components.Shell
import dev.placeholder.web.components.StateScreen
import dev.placeholder.web.components.load
import dev.placeholder.web.escapeHtml
import dev.placeholder.web.formatDate
import dev.placeholder.web.formatLines
import dev.placeholder.web.highlight.rememberHighlightedLines
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Code
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Pre
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLPreElement
import org.w3c.dom.Range
import org.w3c.dom.asList

@Page("{slug}")
@Composable
fun SnipPage() {
    val slug = rememberPageContext().route.params["slug"].orEmpty()
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(slug) { mutableStateOf<Load<SnipDto>>(Load.Pending) }

    LaunchedEffect(slug, attempt) {
        state = Load.Pending
        state = load { Api.snip(slug) }
    }

    LoadedPage(
        state = state,
        title = null,
        expiredSub = "Whoever made it chose for it to stop working after a while.",
        expiredAction = { Anchor(Paths.HOME, { classes("act") }) { Text("What is placeholder?") } },
        failedSub = "Your link is safe. This is a problem loading it, not with the link itself.",
        onRetry = { attempt++ },
        missing = { MissingScreen("/$slug") },
    ) { snip -> SnipView(snip) }
}

@Composable
fun MissingScreen(path: String) {
    Shell(title = "Not found") {
        StateScreen(
            lead = "Nothing lives at $path.",
            sub = "The link may be mistyped, or it was never made.",
        ) {
            Anchor(Paths.HOME, { classes("act") }) { Text("Go to placeholder") }
        }
    }
}

@Composable
private fun SnipView(snip: SnipDto) {
    if (snip.kind == SnipKind.LINK) {
        // Reached through in-app navigation; the server would normally redirect before the page loads.
        LaunchedEffect(snip.slug) { window.location.replace(snip.content) }
        Shell { Loading() }
        return
    }

    val label = Languages.name(snip.language)
    val url = "${window.location.origin}/${snip.slug}"

    val details =
        buildList {
            add(formatLines(snip.lines))
            add(formatDate(snip.createdAt.toDouble()))
            snip.updatedAt?.let { add("edited ${formatDate(it.toDouble())}") }
            snip.expiresAt?.let { add("expires ${formatDate(it.toDouble())}") }
        }.joinToString(", ")

    Shell(title = label) {
        Div({ classes("view") }) {
            // Came here from your list: offer the way back, through history so the list keeps its place.
            if (Navigation.previous == Paths.LINKS) {
                Div({ classes("backline") }) {
                    Button({
                        classes("act")
                        attr("type", "button")
                        onClick { window.history.back() }
                    }) { Text("Back to your links") }
                }
            }
            // What it is and what you can do with it, pinned above the content so it's never a scroll away.
            Div({ classes("snip-bar") }) {
                Span({ classes("kind") }) {
                    B { Text(label) }
                    Text(", $details")
                }
                Div({ classes("actions", "push") }) {
                    CopyAction(snip.content, label = "Copy", done = "Copied")
                    CopyAction(url)
                    A(Paths.raw(snip.slug), { classes("act") }) { Text("Raw") }
                    if (snip.owned) {
                        Anchor(Paths.edit(snip.slug), { classes("act") }) { Text("Edit") }
                        Anchor(Paths.stats(snip.slug), { classes("act") }) { Text("Visits") }
                    } else {
                        Anchor(Paths.copyOf(snip.slug), { classes("act") }) { Text("Edit a copy") }
                    }
                }
            }
            if (snip.kind == SnipKind.CODE) CodeSheet(snip) else ProseSheet(snip)
        }
    }
}

@Composable
private fun CodeSheet(snip: SnipDto) {
    // One row per source line: long lines wrap on their own row, and their number stays beside their start.
    val plain =
        remember(snip.content) {
            snip.content
                .trimEnd('\n')
                .lines()
                .map(::escapeHtml)
        }
    val lines = rememberHighlightedLines(snip.content, snip.language) ?: plain
    Pre({
        classes("sheet")
        copiesPlainText()
        // The line-number column is as wide as the last line's number, however long the code is.
        style { property("--digits", lines.size.toString().length) }
    }) {
        HtmlCode(remember(lines) { numbered(lines) })
    }
}

/**
 * The rows as HTML, all at once: as elements of their own, the page takes seconds to put thousands of them in place.
 * The line break isn't drawn, but it's part of what a selection copies, and it gives an empty line its height.
 */
private fun numbered(lines: List<String>): String =
    buildString {
        lines.forEachIndexed { index, html ->
            append("<span class=\"line\"><span class=\"no\" aria-hidden=\"true\">").append(index + 1).append("</span>")
            append("<span class=\"src\">").append(html).append("\n</span></span>")
        }
    }

@Composable
private fun ProseSheet(snip: SnipDto) {
    Pre({
        classes("prose")
        copiesPlainText()
    }) {
        HighlightedCode(snip.content, snip.language)
    }
}

@Composable
private fun HighlightedCode(
    content: String,
    language: String?,
) {
    val html = rememberHighlightedLines(content, language)?.joinToString("\n")
    if (html == null) Code { Text(content) } else HtmlCode(html)
}

/**
 * Copying a selection gives the text as it was pasted: no colors or fonts carried into the document it lands in, no
 * line numbers, and every line break and indent where it was.
 */
private fun AttrsScope<HTMLPreElement>.copiesPlainText() {
    onCopy { event ->
        val selection = document.asDynamic().getSelection().unsafeCast<Selection?>()
        if (selection == null || selection.isCollapsed) return@onCopy
        val picked = selection.getRangeAt(0).cloneContents()
        picked.querySelectorAll(".no").asList().forEach { it.parentNode?.removeChild(it) }
        event.clipboardData?.setData("text/plain", picked.textContent.orEmpty())
        event.preventDefault()
    }
}

private external interface Selection {
    val isCollapsed: Boolean

    fun getRangeAt(index: Int): Range
}
