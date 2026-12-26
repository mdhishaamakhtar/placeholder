package dev.placeholder.web.highlight

import dev.placeholder.shared.Languages
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.promise
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(DelicateCoroutinesApi::class)
class GrammarTest {
    private suspend fun rolesIn(
        code: String,
        language: String,
    ): Map<String, Role?> =
        assertNotNull(Grammar.of(language, code), language)
            .read(code, after = null)
            .lines
            .flatten()
            .associate { it.text.trim() to it.role }

    /**
     * Every language in the menu can be colored. This is also what finds a grammar this browser can't run. In parts,
     * because the test runner stops a test after two seconds.
     */
    private fun assertColored(part: Int): Promise<Unit> =
        GlobalScope.promise {
            val code = "if x == 1 { return \"a\" } // b\n# c\nfn main() end\n<p class=\"a\">b</p>"
            val broken =
                Languages.ALL.filterIndexed { index, _ -> index % PARTS == part }.filter { language ->
                    highlightLines(code, language.id)?.size != 4
                }
            assertEquals("", broken.joinToString { it.id })
        }

    @Test
    fun everyLanguageHasAGrammar1() = assertColored(0)

    @Test
    fun everyLanguageHasAGrammar2() = assertColored(1)

    @Test
    fun everyLanguageHasAGrammar3() = assertColored(2)

    @Test
    fun everyLanguageHasAGrammar4() = assertColored(3)

    @Test
    fun everyLanguageHasAGrammar5() = assertColored(4)

    @Test
    fun everyLanguageHasAGrammar6() = assertColored(5)

    @Test
    fun everyLanguageHasAGrammar7() = assertColored(6)

    @Test
    fun everyLanguageHasAGrammar8() = assertColored(7)

    @Test
    fun theLanguagesPeopleAskedForAreColored(): Promise<Unit> =
        GlobalScope.promise {
            assertEquals(Role.KEYWORD, rolesIn("pub fn main() { 1 }", "gleam")["fn"])
            assertEquals(Role.KEYWORD, rolesIn("const x: u8 = 1;", "zig")["const"])
            assertEquals(Role.NUMBER, rolesIn("const x: u8 = 1;", "zig")["1"])
            assertEquals(Role.KEYWORD, rolesIn("defmodule A do\nend", "elixir")["defmodule"])
            assertEquals(Role.KEYWORD, rolesIn("let f x = x", "fsharp")["let"])
            assertEquals(Role.KEYWORD, rolesIn("SELECT id FROM users", "sql")["SELECT"])
            assertEquals(Role.TYPE, rolesIn("public class Main {}", "java")["Main"])
            assertEquals(Role.FUNCTION, rolesIn("def add(a):\n  pass", "python")["add"])
            assertEquals(Role.ATTRIBUTE, rolesIn("{\"a\": 1}", "json")["\"a\""])
            assertEquals(Role.COMMENT, rolesIn("x = 1 -- note", "lua")["-- note"])
        }

    @Test
    fun aCommentCarriesOnIntoTheNextPart(): Promise<Unit> =
        GlobalScope.promise {
            val grammar = assertNotNull(Grammar.of("kotlin", ""))
            val first = grammar.read("/* open", after = null)
            assertEquals(
                Role.COMMENT,
                grammar
                    .read("val x = 1 */", first.end)
                    .lines
                    .first()
                    .first()
                    .role,
            )
        }

    @Test
    fun sourceIsEscaped(): Promise<Unit> =
        GlobalScope.promise {
            for (language in listOf("xml", "javascript", "markdown")) {
                val html = assertNotNull(highlightLines("<img src=x onerror=\"alert(1)\">", language)).joinToString("")
                assertTrue("<img" !in html, "$language: $html")
            }
        }

    @Test
    fun plainTextAndUnknownLanguagesHaveNone(): Promise<Unit> =
        GlobalScope.promise {
            assertNull(highlightLines("hello", null))
            assertNull(highlightLines("hello", "nonsense"))
        }

    private companion object {
        const val PARTS = 8
    }
}
