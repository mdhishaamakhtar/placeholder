package dev.placeholder.web.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import dev.placeholder.web.isSubmitShortcut
import kotlinx.browser.document
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.TextArea
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLTextAreaElement

private const val LABEL = "Paste a link, code, or text"

/**
 * The paste area. It starts as a plain text field, so it takes a paste the moment the page is up, and becomes the code
 * editor once that has downloaded, with the text and cursor where they were. If the download fails, the text field
 * stays, and everything but the editor's extras still works.
 */
@Composable
fun Composer(
    state: EditorState,
    onSubmit: () -> Unit,
) {
    val submit by rememberUpdatedState(onSubmit)
    var host by remember { mutableStateOf<HTMLElement?>(null) }
    var area by remember { mutableStateOf<HTMLTextAreaElement?>(null) }
    var editor by remember { mutableStateOf<CodeEditor?>(null) }
    val readOnly = state.busy != Busy.NONE
    val language = state.detection?.takeUnless { it.isLink }?.language

    LaunchedEffect(host) {
        val parent = host ?: return@LaunchedEffect
        val codeMirror =
            try {
                CodeMirror.load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                console.warn("The code editor didn't load; using a plain text field", e)
                return@LaunchedEffect
            }
        val focused = area != null && document.activeElement == area
        val start = area?.selectionStart ?: 0
        val end = area?.selectionEnd ?: 0
        editor =
            CodeEditor(
                codeMirror,
                EditorSetup(parent, LABEL, onText = state::edit, onSubmit = { submit() }),
                text = state.text,
                selection = start..end,
            ).also { if (focused) it.focus() }
    }
    DisposableEffect(Unit) { onDispose { editor?.destroy() } }

    // Reads the state when it runs, not when it was composed: by then another key may have been pressed.
    LaunchedEffect(editor, state.text, readOnly) {
        editor?.show(state.text)
        editor?.setReadOnly(readOnly)
    }
    LaunchedEffect(editor, language) { editor?.setLanguage(language) }
    LaunchedEffect(editor, language, state.text) { editor?.matchIndentation() }

    Div({ classes("stage") }) {
        Div({
            classes("ghost")
            attr("data-hidden", state.text.isNotEmpty().toString())
        }) {
            Span({ classes("hint") }) { Text("Paste a link, code, or text.") }
        }
        Div({
            classes("composer")
            ref { element ->
                host = element
                onDispose { host = null }
            }
        })
        if (editor == null) {
            TextArea(value = state.text) {
                classes("composer", "composer-plain")
                attr("spellcheck", "false")
                attr("autocapitalize", "off")
                attr("autocomplete", "off")
                attr("aria-label", LABEL)
                if (readOnly) attr("readonly", "")
                onInput { state.edit(it.value) }
                onKeyDown {
                    if (isSubmitShortcut(it.key, it.metaKey, it.ctrlKey)) {
                        it.preventDefault()
                        submit()
                    }
                }
                ref { element ->
                    area = element
                    element.focus()
                    onDispose { area = null }
                }
            }
        }
    }
}
