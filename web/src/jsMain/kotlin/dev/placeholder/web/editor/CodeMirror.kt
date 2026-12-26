package dev.placeholder.web.editor

import kotlinx.coroutines.await
import org.w3c.dom.HTMLElement
import kotlin.js.Promise

/*
 * CodeMirror 6, typed as far as it's used here. It's downloaded when the editor opens, not with the site's script: most
 * visitors only ever open a link. Its own documentation (codemirror.net/docs/ref) explains each of these.
 */

private fun importState(): Promise<StateModule> = js("import('@codemirror/state')")

private fun importView(): Promise<ViewModule> = js("import('@codemirror/view')")

private fun importLanguage(): Promise<LanguageModule> = js("import('@codemirror/language')")

private fun importCommands(): Promise<CommandsModule> = js("import('@codemirror/commands')")

private fun importAutocomplete(): Promise<AutocompleteModule> = js("import('@codemirror/autocomplete')")

private fun importSearch(): Promise<SearchModule> = js("import('@codemirror/search')")

class CodeMirror private constructor(
    val state: StateModule,
    val view: ViewModule,
    val language: LanguageModule,
    val commands: CommandsModule,
    val autocomplete: AutocompleteModule,
    val search: SearchModule,
) {
    companion object {
        suspend fun load(): CodeMirror {
            // Asked for together, so they download at the same time, and fail as one.
            val modules =
                Promise
                    .all(
                        arrayOf<Promise<Any>>(
                            importState(),
                            importView(),
                            importLanguage(),
                            importCommands(),
                            importAutocomplete(),
                            importSearch(),
                        ),
                    ).await()
            return CodeMirror(
                modules[0].unsafeCast<StateModule>(),
                modules[1].unsafeCast<ViewModule>(),
                modules[2].unsafeCast<LanguageModule>(),
                modules[3].unsafeCast<CommandsModule>(),
                modules[4].unsafeCast<AutocompleteModule>(),
                modules[5].unsafeCast<SearchModule>(),
            )
        }
    }
}

/** `new target(...arguments)`, for a class that arrived with an `import()` and so has no Kotlin constructor. */
@JsName("Reflect")
private external object Reflect {
    fun construct(
        target: Any,
        arguments: Array<Any?>,
    ): Any
}

fun <T : Any> newInstance(
    target: ClassOf<T>,
    vararg arguments: Any?,
): T = Reflect.construct(target, arrayOf(*arguments)).unsafeCast<T>()

/** A JavaScript class whose instances are [T]. */
external interface ClassOf<out T>

external interface Extension

external interface Facet<in T> {
    fun of(value: T): Extension
}

/** Changes a document. Returns false when it doesn't apply, so the next key binding gets a try. */
typealias Command = (EditorView) -> Boolean

// ---------- @codemirror/state

external interface StateModule {
    @JsName("EditorState")
    val editorState: EditorStateClass

    @JsName("StateField")
    val stateField: StateFieldClass

    @JsName("StateEffect")
    val stateEffect: StateEffectClass

    @JsName("Compartment")
    val compartment: ClassOf<Compartment>

    @JsName("Transaction")
    val transaction: TransactionClass

    @JsName("Prec")
    val prec: Precedence
}

external interface EditorStateClass {
    val readOnly: Facet<Boolean>
    val tabSize: Facet<Int>

    fun create(config: dynamic): CodeState
}

external interface CodeState {
    val doc: Doc
    val selection: CodeSelection
    val readOnly: Boolean

    fun <T> field(field: StateField<T>): T

    fun replaceSelection(text: String): Any
}

external interface CodeSelection {
    val main: SelectionRange
}

external interface SelectionRange {
    val from: Int
    val to: Int
    val head: Int
    val empty: Boolean
}

external interface Doc {
    val length: Int
    val lines: Int

    /** By number, from 1. */
    fun line(number: Int): Line

    fun lineAt(position: Int): Line

    fun sliceString(
        from: Int,
        to: Int = definedExternally,
    ): String
}

external interface Line {
    val from: Int
    val to: Int
    val number: Int
    val text: String
}

external interface StateField<T> : Extension

external interface StateFieldClass {
    fun <T> define(config: dynamic): StateField<T>
}

external interface StateEffectClass {
    fun <T> define(): StateEffectType<T>
}

external interface StateEffectType<T> {
    fun of(value: T): StateEffect<T>
}

external interface StateEffect<T> {
    val value: T

    @JsName("is")
    fun isOf(type: StateEffectType<*>): Boolean
}

external interface Transaction {
    val changes: ChangeSet
    val effects: Array<StateEffect<*>>
}

external interface TransactionClass {
    val addToHistory: AnnotationType<Boolean>
}

external interface AnnotationType<T> {
    fun of(value: T): Any
}

external interface ChangeSet {
    fun iterChangedRanges(action: (fromA: Int, toA: Int, fromB: Int, toB: Int) -> Unit)
}

/** A part of the setup that can be swapped while the editor runs. */
external interface Compartment {
    fun of(extension: Any): Extension

    fun reconfigure(extension: Any): StateEffect<*>
}

external interface Precedence {
    fun highest(extension: Any): Extension
}

// ---------- @codemirror/view

external interface ViewModule {
    @JsName("EditorView")
    val editorView: EditorViewClass

    @JsName("Decoration")
    val decoration: DecorationClass

    val keymap: Facet<Array<out Any>>
}

external interface EditorViewClass : ClassOf<EditorView> {
    val lineWrapping: Extension
    val updateListener: Facet<(ViewUpdate) -> Unit>
    val contentAttributes: Facet<Any>
    val decorations: DecorationsFacet
}

external interface DecorationsFacet {
    fun from(field: StateField<DecorationSet>): Extension
}

external interface EditorView {
    val state: CodeState
    val viewport: Viewport

    fun dispatch(transaction: dynamic)

    fun focus()

    fun destroy()
}

external interface Viewport {
    val from: Int
    val to: Int
}

external interface ViewUpdate {
    val docChanged: Boolean
    val viewportChanged: Boolean
    val changes: ChangeSet
    val startState: CodeState
    val state: CodeState
}

external interface DecorationClass {
    val none: DecorationSet

    fun mark(options: dynamic): Decoration
}

external interface Decoration {
    fun range(
        from: Int,
        to: Int,
    ): DecorationRange
}

external interface DecorationRange

external interface DecorationSet {
    fun map(changes: ChangeSet): DecorationSet

    fun update(options: dynamic): DecorationSet

    fun between(
        from: Int,
        to: Int,
        action: (from: Int, to: Int, decoration: dynamic) -> Any?,
    )
}

// ---------- @codemirror/language

external interface LanguageModule {
    val indentUnit: Facet<String>
    val indentService: Facet<(IndentContext, Int) -> Int?>

    fun bracketMatching(): Extension
}

external interface IndentContext {
    /** Columns one step of indentation takes. */
    val unit: Int

    val state: CodeState

    /** How many columns wide [line] is, tabs included. */
    fun countColumn(line: String): Int
}

// ---------- @codemirror/commands

external interface CommandsModule {
    val defaultKeymap: Array<Any>
    val historyKeymap: Array<Any>
    val isolateHistory: AnnotationType<String>

    fun history(): Extension

    fun indentMore(view: EditorView): Boolean

    fun indentLess(view: EditorView): Boolean
}

// ---------- @codemirror/autocomplete

external interface AutocompleteModule {
    val completionKeymap: Array<Any>
    val closeBracketsKeymap: Array<Any>

    fun autocompletion(options: dynamic): Extension

    fun closeBrackets(): Extension

    fun acceptCompletion(view: EditorView): Boolean

    fun snippetCompletion(
        template: String,
        completion: dynamic,
    ): Completion
}

external interface Completion

external interface CompletionContext {
    val state: CodeState

    /** Where the cursor is. */
    val pos: Int

    /** True when someone asked for suggestions with Ctrl-Space, instead of just typing. */
    val explicit: Boolean
}

// ---------- @codemirror/search

external interface SearchModule {
    val searchKeymap: Array<Any>

    fun search(options: dynamic): Extension
}

/** The editor's place on the page, and what it tells the page. */
class EditorSetup(
    val parent: HTMLElement,
    val label: String,
    val onText: (String) -> Unit,
    val onSubmit: () -> Unit,
)
