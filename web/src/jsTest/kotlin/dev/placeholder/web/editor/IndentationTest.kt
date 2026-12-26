package dev.placeholder.web.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IndentationTest {
    @Test
    fun theTextsOwnIndentationWins() {
        assertEquals("  ", Indentation.unitOf("def f():\n  if x:\n    return 1", "python"))
        assertEquals("    ", Indentation.unitOf("a {\n    b {\n        c\n    }\n}", "css"))
        assertEquals("\t", Indentation.unitOf("a {\n\tb\n}", "java"))
    }

    @Test
    fun otherwiseItsTheLanguagesUsualStyle() {
        assertEquals("    ", Indentation.unitOf("", "python"))
        assertEquals("\t", Indentation.unitOf("package main", "go"))
        assertEquals("  ", Indentation.unitOf("", "json"))
        assertEquals("  ", Indentation.unitOf("", null))
    }

    @Test
    fun aLineThatOpensABlockIndentsTheNext() {
        assertTrue(Indentation.opensBlock("if (x) {", "java"))
        assertTrue(Indentation.opensBlock("def f():", "python"))
        assertTrue(Indentation.opensBlock("  def run do", "elixir"))
        assertFalse(Indentation.opensBlock("case 1:", "java"))
        assertFalse(Indentation.opensBlock("return x", "python"))
        assertFalse(Indentation.opensBlock("Things to bring:", null))
    }
}
