package dev.placeholder.web.editor

/** How code is indented: with tabs, or with so many spaces. */
object Indentation {
    private const val SAMPLE_LINES = 400
    private const val MAX_SPACES = 8

    /** Languages whose own style is tabs. */
    private val TABS = setOf("go", "make", "v")

    /** Languages mostly written with four spaces. The rest are mostly written with two. */
    private val FOUR_SPACES =
        setOf(
            "python",
            "kotlin",
            "java",
            "rust",
            "csharp",
            "c",
            "cpp",
            "php",
            "swift",
            "zig",
            "fsharp",
            "perl",
            "powershell",
            "objective-c",
            "solidity",
            "sql",
            "erlang",
            "groovy",
            "d",
            "odin",
            "mojo",
            "vb",
            "matlab",
            "julia",
        )

    /** The text's own indentation if it has any, so what's added matches what's there. */
    fun unitOf(
        text: String,
        language: String?,
    ): String {
        var tabs = 0
        val steps = mutableMapOf<Int, Int>()
        var previous = 0
        for (line in text.lineSequence().take(SAMPLE_LINES)) {
            if (line.isBlank()) continue
            if (line.startsWith('\t')) tabs++
            val spaces = line.length - line.trimStart(' ').length
            // How far one line goes in from the one before is the step; two or more, since one space is alignment.
            val step = spaces - previous
            if (step in 2..MAX_SPACES) steps[step] = (steps[step] ?: 0) + 1
            previous = spaces
        }
        val common = steps.maxByOrNull { it.value }
        return when {
            tabs > 0 && tabs >= steps.values.sum() -> "\t"
            common != null -> " ".repeat(common.key)
            language in TABS -> "\t"
            language in FOUR_SPACES -> "    "
            else -> "  "
        }
    }

    private const val OPENERS = "{[("

    /** Languages where a colon at the end of a line starts a block. */
    private val COLON_OPENS = setOf("python", "yaml", "mojo", "gdscript", "nim")

    /** Languages where these words at the end of a line do. */
    private val WORDS_OPEN =
        mapOf(
            "elixir" to Regex("\\b(do|else|->|fn .*->)$"),
            "ruby" to
                Regex(
                    "^\\s*(def|class|module|if|unless|while|case|begin|else|elsif)\\b(?!.*\\bend$)|\\bdo( \\|.*\\|)?$",
                ),
            "lua" to Regex("\\b(then|do|else|function *\\(.*\\)|function .*\\))$"),
            "bash" to Regex("\\b(then|do|else)$"),
        )

    /** Whether the line after [line] belongs one step further in. */
    fun opensBlock(
        line: String,
        language: String?,
    ): Boolean {
        if (language == null || language == "markdown") return false
        val code = line.trimEnd()
        return when {
            code.isEmpty() -> false
            code.last() in OPENERS -> true
            code.last() == ':' -> language in COLON_OPENS
            else -> WORDS_OPEN[language]?.containsMatchIn(code) == true
        }
    }
}
