package dev.placeholder.web.editor

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.promise
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(DelicateCoroutinesApi::class)
class KeywordsTest {
    @Test
    fun languagesOfferTheirKeywords(): Promise<Unit> =
        GlobalScope.promise {
            val expected =
                mapOf(
                    "json" to "null",
                    "sql" to "select",
                    "go" to "func",
                    "java" to "class",
                    "c" to "typedef",
                    "cpp" to "namespace",
                    "python" to "lambda",
                    "javascript" to "const",
                    "typescript" to "interface",
                    "rust" to "impl",
                    "kotlin" to "suspend",
                    "zig" to "comptime",
                    "gleam" to "opaque",
                    // Not among highlight.js's common languages, so these download the rest.
                    "elixir" to "defmodule",
                    "scala" to "trait",
                    "haskell" to "where",
                    "racket" to "define",
                    "dart" to "async",
                    "erlang" to "receive",
                )
            val missing = expected.filterNot { (language, word) -> word in Keywords.of(language) }
            assertTrue(missing.isEmpty(), missing.toString())
        }

    @Test
    fun plainTextHasNone(): Promise<Unit> = GlobalScope.promise { assertTrue(Keywords.of(null).isEmpty()) }
}
