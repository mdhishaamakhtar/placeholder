package dev.placeholder.web.highlight

import dev.placeholder.web.looksLikeHtml
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlin.js.Promise
import kotlin.js.json

/** A piece of a line: [length] characters from [offset], counted from the start of the text that was read. */
class Token(
    val text: String,
    val offset: Int,
    val role: Role?,
)

/** Text split into tokens, a list for each line, and what the grammar needs to know to go on from its end. */
class Tokens(
    val lines: List<List<Token>>,
    val end: GrammarState,
)

/** One language's rules for reading code. It can read a text in parts: pass the end of one part to the next. */
class Grammar internal constructor(
    private val highlighter: ShikiHighlighter,
    private val id: String,
) {
    fun read(
        text: String,
        after: GrammarState?,
    ): Tokens {
        val options = json("lang" to id, "theme" to THEME, "tokenizeMaxLineLength" to MAX_LINE_CHARS)
        if (after != null) options["grammarState"] = after
        val tokens = highlighter.codeToTokensBase(text, options)
        return Tokens(
            lines = tokens.map { line -> line.map { Token(it.content, it.offset, roleOf(it)) } },
            end = highlighter.getLastGrammarState(tokens),
        )
    }

    companion object {
        /** A longer line is minified or data. Nobody reads those, and coloring one would freeze the page. */
        private const val MAX_LINE_CHARS = 20_000

        private var highlighter: Promise<ShikiHighlighter>? = null
        private val loading = mutableMapOf<String, Promise<Unit>>()

        /**
         * The grammar for [language], downloaded the first time. Null for plain text, for a language nobody has written
         * a grammar for, and when the download fails: code without color is still readable.
         */
        suspend fun of(
            language: String?,
            content: String,
        ): Grammar? {
            // Stored as one language, since that's what they are to people, but a page has scripts and styles in it.
            val id = if (language == "xml" && looksLikeHtml(content)) "html" else language ?: return null
            return try {
                val languages = importLanguages().await().bundledLanguages
                val download = languages[id] ?: return null
                val shiki = highlighter().await()
                loading.getOrPut(id) { shiki.loadLanguage(download) }.await()
                Grammar(shiki, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                console.warn("No highlighting for $id", e)
                highlighter = null
                loading.clear()
                null
            }
        }

        private fun highlighter(): Promise<ShikiHighlighter> =
            highlighter ?: importShiki()
                .then { shiki ->
                    importEngine().then { regex ->
                        shiki.createHighlighterCore(
                            json(
                                "themes" to arrayOf(rolesTheme),
                                "langs" to emptyArray<Any>(),
                                // A pattern this browser can't run is skipped instead of losing the whole language.
                                "engine" to regex.createJavaScriptRegexEngine(json("forgiving" to true)),
                            ),
                        )
                    }
                }.unsafeCast<Promise<ShikiHighlighter>>()
                .also { highlighter = it }
    }
}
