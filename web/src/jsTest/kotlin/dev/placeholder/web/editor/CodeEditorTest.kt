package dev.placeholder.web.editor

import kotlinx.browser.document
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.promise
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.KeyboardEventInit
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the keys do, in the real editor. */
@OptIn(DelicateCoroutinesApi::class)
class CodeEditorTest {
    private class Typing(
        private val host: HTMLElement,
        val editor: CodeEditor,
    ) {
        fun press(
            key: String,
            code: Int,
            shift: Boolean = false,
            ctrl: Boolean = false,
        ) {
            val event =
                KeyboardEvent(
                    "keydown",
                    KeyboardEventInit(
                        key = key,
                        shiftKey = shift,
                        ctrlKey = ctrl,
                        bubbles = true,
                        cancelable = true,
                    ).also { it.asDynamic().keyCode = code },
                )
            host.querySelector(".cm-content")!!.dispatchEvent(event)
        }
    }

    /** Runs [keys] in an editor holding [text], with `|` where the cursor is or around the selection. */
    private fun after(
        text: String,
        language: String?,
        expected: String,
        keys: Typing.() -> Unit,
    ): Promise<Unit> =
        GlobalScope.promise {
            val host = document.createElement("div") as HTMLElement
            document.body!!.appendChild(host)
            val start = text.indexOf('|')
            val end = text.lastIndexOf('|').let { if (it > start) it - 1 else start }
            var now = text.replace("|", "")
            val editor =
                CodeEditor(
                    CodeMirror.load(),
                    EditorSetup(host, "Code", onText = { now = it }, onSubmit = { now = "submitted" }),
                    now,
                    start..end,
                )
            editor.setLanguage(language)
            editor.matchIndentation()
            Typing(host, editor).keys()
            editor.destroy()
            host.remove()
            assertEquals(expected, now)
        }

    @Test
    fun tabGoesToTheNextIndentStop() = after("a|", "json", "a ") { press("Tab", TAB) }

    @Test
    fun tabMovesSelectedLinesIn() = after("|a\nb|", "python", "    a\n    b") { press("Tab", TAB) }

    @Test
    fun shiftTabMovesThemBackOut() = after("|    a\n    b|", "python", "a\nb") { press("Tab", TAB, shift = true) }

    @Test
    fun enterKeepsTheIndentation() = after("  a|", "json", "  a\n  ") { press("Enter", ENTER) }

    @Test
    fun enterGoesInAfterAnOpenedBlock() = after("def f():|", "python", "def f():\n    ") { press("Enter", ENTER) }

    @Test
    fun enterBetweenBracesOpensThemUp() = after("f() {|}", "javascript", "f() {\n  \n}") { press("Enter", ENTER) }

    @Test
    fun undoTakesBackOnlyWhatReplacedTheText() =
        after("{}|", "json", "{}") {
            editor.show("{\n}")
            press("z", Z, ctrl = true)
        }

    @Test
    fun undoKeepsTextThatWasLoaded() =
        after("|", "json", "loaded") {
            editor.show("loaded")
            press("z", Z, ctrl = true)
        }

    @Test
    fun controlEnterSaves() = after("a|", null, "submitted") { press("Enter", ENTER, ctrl = true) }

    private companion object {
        const val TAB = 9
        const val ENTER = 13
        const val Z = 90
    }
}
