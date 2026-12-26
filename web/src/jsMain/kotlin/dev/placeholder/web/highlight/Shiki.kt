package dev.placeholder.web.highlight

import kotlin.js.Promise
import kotlin.js.json

/*
 * Shiki, typed as far as it's used here. It colors code with the same grammars as VS Code. Everything comes in with
 * `import()`, which webpack turns into files of their own: a visitor downloads the highlighter when a page has code on
 * it, and only the grammar that code needs.
 */

internal fun importShiki(): Promise<ShikiCore> = js("import('shiki/core')")

/** Grammars are made of regular expressions; this runs them on the browser's own, so there's no WebAssembly to allow. */
internal fun importEngine(): Promise<ShikiEngine> = js("import('shiki/engine/javascript')")

internal fun importLanguages(): Promise<ShikiLanguages> = js("import('shiki/langs')")

internal external interface ShikiCore {
    fun createHighlighterCore(options: dynamic): Promise<ShikiHighlighter>
}

internal external interface ShikiEngine {
    fun createJavaScriptRegexEngine(options: dynamic): Any
}

internal external interface ShikiLanguages {
    /** Language id to a function that downloads its grammar. */
    val bundledLanguages: dynamic
}

internal external interface ShikiHighlighter {
    fun loadLanguage(grammar: Any): Promise<Unit>

    fun codeToTokensBase(
        code: String,
        options: dynamic,
    ): Array<Array<ShikiToken>>

    fun getLastGrammarState(tokens: Array<Array<ShikiToken>>): GrammarState
}

internal external interface ShikiToken {
    val content: String

    /** Where it starts, counted from the start of the code. */
    val offset: Int
    val color: String?
}

/** What a grammar remembers from one line to the next, such as being inside a comment. */
external interface GrammarState

internal const val THEME = "roles"

/**
 * Shiki paints with colors, and ours are in styles.css, where they follow the visitor's theme. So this theme's "colors"
 * are only numbers: 1 is the first [Role], 2 the second. [roleOf] reads them back.
 */
internal val rolesTheme =
    json(
        "name" to THEME,
        "type" to "dark",
        "fg" to colorOf(0),
        "bg" to colorOf(0),
        "settings" to
            Role.entries
                .map { role ->
                    json(
                        "scope" to arrayOf(*role.scopes),
                        "settings" to json("foreground" to colorOf(role.ordinal + 1)),
                    )
                }.toTypedArray(),
    )

private fun colorOf(number: Int): String = "#" + number.toString(16).padStart(6, '0')

internal fun roleOf(token: ShikiToken): Role? =
    token.color
        ?.removePrefix("#")
        ?.toIntOrNull(16)
        ?.let { Role.entries.getOrNull(it - 1) }
