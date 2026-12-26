package dev.placeholder.web.editor

import dev.placeholder.web.highlight.Grammar
import kotlin.js.json

/**
 * The CodeMirror editor: what the keys do and how it's put together. It holds the text while it's being typed;
 * [EditorState] is told about every change, and [show] brings in changes made elsewhere (loading a link, Prettify).
 */
class CodeEditor(
    private val codeMirror: CodeMirror,
    private val setup: EditorSetup,
    text: String,
    selection: IntRange,
) {
    private val highlight = LiveHighlight(codeMirror)
    private val completions = Completions(codeMirror, highlight)

    private val writable = newInstance(codeMirror.state.compartment)
    private val indent = newInstance(codeMirror.state.compartment)
    private val brackets = newInstance(codeMirror.state.compartment)

    private var language: String? = null
    private var unit = "  "

    /** The text as the page last knew it. Comparing against this is cheaper than writing the document out again. */
    private var known = text.withoutCarriageReturns()

    private val view: EditorView =
        newInstance(
            codeMirror.view.editorView,
            json(
                "parent" to setup.parent,
                "state" to
                    codeMirror.state.editorState.create(
                        json(
                            "doc" to known,
                            "selection" to
                                json(
                                    "anchor" to selection.first.coerceIn(0, known.length),
                                    "head" to selection.last.coerceIn(0, known.length),
                                ),
                            "extensions" to extensions(),
                        ),
                    ),
            ),
        )

    init {
        highlight.attach(view)
    }

    private fun extensions(): Array<Any> =
        arrayOf(
            // First, so they come before CodeMirror's own meaning for the same keys.
            codeMirror.state.prec.highest(
                codeMirror.view.keymap.of(arrayOf(submit("Meta-Enter"), submit("Ctrl-Enter"))),
            ),
            codeMirror.commands.history(),
            codeMirror.language.bracketMatching(),
            codeMirror.language.indentService.of { context, position ->
                val line = context.state.doc.lineAt(position)
                val before = line.text.substring(0, position - line.from)
                val step = if (Indentation.opensBlock(before, language)) context.unit else 0
                context.countColumn(before.takeWhile { it == ' ' || it == '\t' }) + step
            },
            codeMirror.state.editorState.tabSize
                .of(TAB_COLUMNS),
            codeMirror.view.editorView.lineWrapping,
            codeMirror.search.search(json("top" to true)),
            completions.extension,
            highlight.extension,
            writable.of(emptyArray<Any>()),
            indent.of(codeMirror.language.indentUnit.of(unit)),
            brackets.of(emptyArray<Any>()),
            codeMirror.view.keymap.of(
                arrayOf(
                    *codeMirror.autocomplete.closeBracketsKeymap,
                    *codeMirror.autocomplete.completionKeymap,
                    json("key" to "Tab", "run" to ::onTab, "shift" to codeMirror.commands::indentLess),
                    *codeMirror.search.searchKeymap,
                    *codeMirror.commands.historyKeymap,
                    *codeMirror.commands.defaultKeymap,
                ),
            ),
            codeMirror.view.editorView.contentAttributes.of(
                json(
                    "aria-label" to setup.label,
                    // Tab indents here, so say how to get past it with the keyboard.
                    "aria-description" to "Tab indents. To move on instead, press Escape, then Tab.",
                    "autocapitalize" to "off",
                    "spellcheck" to "false",
                ),
            ),
            codeMirror.view.editorView.updateListener.of { update ->
                if (update.docChanged) {
                    known = update.state.doc.toString()
                    setup.onText(known)
                }
            },
        )

    private fun submit(key: String) =
        json(
            "key" to key,
            "run" to {
                setup.onSubmit()
                true
            },
        )

    /** Takes the suggestion if there is one, moves selected lines in, and otherwise goes to the next indent stop. */
    private fun onTab(view: EditorView): Boolean {
        if (codeMirror.autocomplete.acceptCompletion(view)) return true
        if (view.state.readOnly) return false
        val selected = view.state.selection.main
        if (!selected.empty) return codeMirror.commands.indentMore(view)
        val line = view.state.doc.lineAt(selected.head)
        val typed = line.text.substring(0, selected.head - line.from)
        val step =
            when {
                unit == "\t" -> unit
                '\t' in typed -> unit
                else -> " ".repeat(unit.length - typed.length % unit.length)
            }
        view.dispatch(view.state.replaceSelection(step))
        return true
    }

    /** Puts in text from somewhere else, unless it's what's here already. Undo brings back what it replaced. */
    fun show(text: String) {
        val wanted = text.withoutCarriageReturns()
        if (wanted == known) return
        val replacesNothing = known.isEmpty()
        known = wanted
        view.dispatch(
            json(
                "changes" to json("from" to 0, "to" to view.state.doc.length, "insert" to wanted),
                "annotations" to
                    arrayOf(
                        // Undoing the arrival of a link's text would leave an empty editor, which nobody means by "undo".
                        codeMirror.state.transaction.addToHistory
                            .of(!replacesNothing),
                        // A step of its own: undoing Prettify shouldn't also undo what was typed just before it.
                        codeMirror.commands.isolateHistory.of("full"),
                    ),
            ),
        )
    }

    suspend fun setLanguage(language: String?) {
        this.language = language
        completions.use(language)
        // Closing brackets for someone is help in code and a nuisance in prose, where ":)" is a whole thought.
        val inCode = language != null && language != "markdown"
        view.dispatch(
            json(
                "effects" to
                    brackets.reconfigure(
                        if (inCode) codeMirror.autocomplete.closeBrackets() else emptyArray<Any>(),
                    ),
            ),
        )
        highlight.use(Grammar.of(language, known))
    }

    /** Keeps Tab in step with how the text is indented. */
    fun matchIndentation() {
        val current = Indentation.unitOf(known, language)
        if (current == unit) return
        unit = current
        view.dispatch(json("effects" to indent.reconfigure(codeMirror.language.indentUnit.of(current))))
    }

    fun setReadOnly(readOnly: Boolean) {
        if (view.state.readOnly == readOnly) return
        view.dispatch(
            json(
                "effects" to
                    writable.reconfigure(
                        codeMirror.state.editorState.readOnly
                            .of(readOnly),
                    ),
            ),
        )
    }

    fun focus() = view.focus()

    fun destroy() {
        highlight.detach()
        view.destroy()
    }

    private companion object {
        /** How wide a tab is drawn, the same as on a link's page (tab-size in styles.css). */
        const val TAB_COLUMNS = 2
    }
}

/** The editor, like a browser's own text field, ends lines with a line feed only. */
private fun String.withoutCarriageReturns(): String =
    if ('\r' in
        this
    ) {
        replace("\r\n", "\n").replace('\r', '\n')
    } else {
        this
    }
