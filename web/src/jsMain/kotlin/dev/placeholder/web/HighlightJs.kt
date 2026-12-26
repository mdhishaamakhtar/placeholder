package dev.placeholder.web

/**
 * highlight.js, for what it's good at besides coloring: guessing a language, and knowing each one's keywords. The
 * coloring itself is Shiki's (see the highlight package).
 */
@JsModule("highlight.js/lib/common")
@JsNonModule
external object HighlightJs : HighlightJsLibrary {
    override fun getLanguage(name: String): HighlightJsLanguage?

    fun highlightAuto(
        code: String,
        languageSubset: Array<String>,
    ): HighlightResult
}

external interface HighlightJsLibrary {
    fun getLanguage(name: String): HighlightJsLanguage?
}

external interface HighlightResult {
    val language: String?
    val relevance: Int
}

external interface HighlightJsLanguage {
    /** The definition as its author wrote it. The registered one is compiled, in place, the first time it's used. */
    fun rawDefinition(): HighlightJsDefinition
}

external interface HighlightJsDefinition {
    /** A string of words, an array of them, or an object holding either under names like `keyword` and `built_in`. */
    val keywords: Any?
}
