package dev.placeholder.web.editor

import dev.placeholder.web.highlight.Grammar
import dev.placeholder.web.highlight.GrammarState
import dev.placeholder.web.highlight.Role
import dev.placeholder.web.highlight.Token
import kotlinx.browser.window
import kotlin.js.Promise
import kotlin.js.json
import kotlin.math.min

/**
 * Colors the code as it's typed. Grammars read from the top, and what a line means depends on the ones above it, so the
 * text is read in batches of lines, remembering how each one ended. An edit only throws away what comes after it, and
 * nothing is read past what's on screen until it's scrolled to. That keeps typing instant in a paste of any size.
 */
class LiveHighlight(
    private val codeMirror: CodeMirror,
) {
    private class Batch(
        val from: Int,
        val to: Int,
        val marks: Array<DecorationRange>,
    )

    private val colored = codeMirror.state.stateEffect.define<Batch>()
    private val cleared = codeMirror.state.stateEffect.define<Unit>()

    private val marks: Map<Role, Decoration> =
        Role.entries.associateWith { codeMirror.view.decoration.mark(json("class" to it.cssClass)) }

    private val field: StateField<DecorationSet> =
        codeMirror.state.stateField.define(
            json(
                "create" to { codeMirror.view.decoration.none },
                "update" to ::repaint,
                "provide" to { field: StateField<DecorationSet> ->
                    codeMirror.view.editorView.decorations
                        .from(field)
                },
            ),
        )

    val extension: Array<Any> =
        arrayOf(
            field,
            codeMirror.view.editorView.updateListener
                .of(::onUpdate),
        )

    private var view: EditorView? = null
    private var grammar: Grammar? = null

    /** How each batch read so far ended. The next one to read is the one after the last of these. */
    private val ends = mutableListOf<GrammarState>()
    private var scheduled = false

    fun attach(view: EditorView) {
        this.view = view
    }

    fun detach() {
        view = null
    }

    fun use(grammar: Grammar?) {
        this.grammar = grammar
        ends.clear()
        view?.dispatch(json("effects" to cleared.of(Unit)))
        schedule()
    }

    /** What the character before [position] is part of. */
    fun roleBefore(
        state: CodeState,
        position: Int,
    ): Role? {
        var role: Role? = null
        state.field(field).between(position - 1, position) { from, to, mark ->
            if (from < position && to >= position) role = Role.entries.find { it.cssClass == mark.spec["class"] }
            null
        }
        return role
    }

    /** Colors move with the text they're on until that text is read again, so nothing flickers while typing. */
    private fun repaint(
        current: DecorationSet,
        transaction: Transaction,
    ): DecorationSet {
        var next = current.map(transaction.changes)
        for (effect in transaction.effects) {
            if (effect.isOf(cleared)) next = codeMirror.view.decoration.none
            if (effect.isOf(colored)) {
                val batch = effect.value.unsafeCast<Batch>()
                next =
                    next.update(
                        json(
                            "filterFrom" to batch.from,
                            "filterTo" to batch.to,
                            "filter" to { _: Int, _: Int, _: Any -> false },
                            "add" to batch.marks,
                        ),
                    )
            }
        }
        return next
    }

    private fun onUpdate(update: ViewUpdate) {
        if (update.docChanged) {
            // Everything before the first change reads as it did.
            var first = update.startState.doc.length
            update.changes.iterChangedRanges { from, _, _, _ -> first = min(first, from) }
            val batch =
                (
                    update.startState.doc
                        .lineAt(first)
                        .number - 1
                ) / BATCH_LINES
            while (ends.size > batch) ends.removeLast()
        }
        if (update.docChanged || update.viewportChanged) schedule()
    }

    /** Right after the current event, which is still before the browser paints. The editor can't be changed from within an update. */
    private fun schedule() {
        if (scheduled) return
        scheduled = true
        Promise.resolve(Unit).then { work() }
    }

    private fun work() {
        scheduled = false
        val view = view ?: return
        val grammar = grammar ?: return
        val doc = view.state.doc
        val lastLine = doc.lineAt(min(view.viewport.to, doc.length)).number
        val start = window.performance.now()
        val effects = mutableListOf<StateEffect<Batch>>()
        while (ends.size * BATCH_LINES < lastLine) {
            if (window.performance.now() - start > SLICE_MS) {
                scheduled = true
                window.setTimeout({ work() }, 0)
                break
            }
            val from = doc.line(ends.size * BATCH_LINES + 1).from
            val to = doc.line(min((ends.size + 1) * BATCH_LINES, doc.lines)).to
            val tokens = grammar.read(doc.sliceString(from, to), ends.lastOrNull())
            ends += tokens.end
            effects +=
                colored.of(
                    Batch(
                        from,
                        to,
                        tokens.lines
                            .flatten()
                            .mapNotNull { it.mark(from) }
                            .toTypedArray(),
                    ),
                )
        }
        if (effects.isNotEmpty()) view.dispatch(json("effects" to effects.toTypedArray()))
    }

    private fun Token.mark(base: Int): DecorationRange? {
        if (role == null || text.isEmpty()) return null
        return marks.getValue(role).range(base + offset, base + offset + text.length)
    }

    private companion object {
        const val BATCH_LINES = 25

        /** Work for this long at most before giving the browser a turn. */
        const val SLICE_MS = 8.0
    }
}
