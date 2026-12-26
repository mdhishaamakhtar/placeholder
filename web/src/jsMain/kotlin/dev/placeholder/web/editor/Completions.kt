package dev.placeholder.web.editor

import dev.placeholder.web.highlight.Role
import kotlin.js.json
import kotlin.math.max
import kotlin.math.min

/**
 * What the editor suggests: the language's keywords and built-in names, ready-made shapes for the common ones, and
 * words already in the text. Only in code: in prose, a list popping up at every word is in the way.
 */
class Completions(
    private val codeMirror: CodeMirror,
    private val highlight: LiveHighlight,
) {
    private var language: String? = null
    private var keywords: Set<String> = emptySet()
    private var snippets: List<Completion> = emptyList()

    val extension: Extension =
        codeMirror.autocomplete.autocompletion(
            json("override" to arrayOf(::suggest), "icons" to false),
        )

    suspend fun use(language: String?) {
        this.language = language
        snippets =
            Snippets.of(language).map {
                codeMirror.autocomplete.snippetCompletion(
                    it.template,
                    json("label" to it.label, "detail" to it.detail, "boost" to SNIPPET_BOOST),
                )
            }
        keywords = Keywords.of(language)
    }

    private fun suggest(context: CompletionContext): Any? {
        if (language == null || language == "markdown" || language == "log") return null
        val line = context.state.doc.lineAt(context.pos)
        val before = line.text.substring(0, context.pos - line.from)
        val typed = WORD_AT_END.find(before)?.value.orEmpty()
        if (!context.explicit && typed.length < MIN_TYPED) return null
        if (!context.explicit && typed.first().isDigit()) return null
        when (highlight.roleBefore(context.state, context.pos)) {
            Role.COMMENT -> return null

            // JSON is nothing but strings, and its keys repeat. Elsewhere a string is prose.
            Role.STRING -> if (language != "json") return null

            else -> Unit
        }

        val words = wordsAround(context)
        // A finished word needs no suggestions, and without a list open, Enter is just Enter.
        if (!context.explicit && (typed in keywords || (words[typed] ?: 0) > 1)) return null

        // SQL is written in either case; suggest it in the one being typed.
        val shout = language == "sql" && typed.any { it.isLetter() } && typed.none { it.isLowerCase() }
        val options =
            snippets +
                keywords.map { completion(if (shout) it.uppercase() else it, KEYWORD_BOOST) } +
                (words.keys - keywords - typed).map { completion(it, WORD_BOOST) }
        return json("from" to context.pos - typed.length, "options" to options.toTypedArray())
    }

    private fun completion(
        label: String,
        boost: Int,
    ): Any = json("label" to label, "boost" to boost)

    /** The words near the cursor and how often each appears. Near, so a very long text doesn't slow typing down. */
    private fun wordsAround(context: CompletionContext): Map<String, Int> {
        val doc = context.state.doc
        val text = doc.sliceString(max(0, context.pos - NEARBY_CHARS), min(doc.length, context.pos + NEARBY_CHARS))
        return WORD
            .findAll(text)
            .map { it.value }
            .filter { it.length > MIN_TYPED }
            .groupingBy { it }
            .eachCount()
    }

    private companion object {
        val WORD = Regex("[A-Za-z_$][\\w$]*")
        val WORD_AT_END = Regex("[\\w$]+$")
        const val MIN_TYPED = 2
        const val NEARBY_CHARS = 50_000

        // Of matches equally good, shapes come first, then the language's words, then the text's.
        const val SNIPPET_BOOST = 2
        const val KEYWORD_BOOST = 1
        const val WORD_BOOST = 0
    }
}
