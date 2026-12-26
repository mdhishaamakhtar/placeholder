package dev.placeholder.shared

/**
 * A language a paste can be in. [id] is what the API stores, and never changes once links use it. [aliases] are other
 * things people type when they look for it: file extensions, old names, what it's used with.
 */
class Language(
    val id: String,
    val name: String,
    vararg val aliases: String,
)

/**
 * Every language placeholder knows, and how it's named to people. Shared so the editor, the link page, page titles, and
 * preview cards always say the same thing. A test checks that each one has a highlighting grammar.
 */
object Languages {
    private val PLAIN = Language("text", "Text", "plain", "none")

    /** What most pastes are, so what the menu offers first. */
    private val COMMON =
        listOf(
            Language("markdown", "Markdown", "md"),
            Language("json", "JSON"),
            Language("sql", "SQL", "mysql", "postgres", "postgresql", "mssql", "oracle", "sqlite"),
            Language("kotlin", "Kotlin", "kt", "kts"),
            Language("java", "Java"),
            Language("python", "Python", "py", "python3", "pandas"),
            Language("javascript", "JavaScript", "js", "node"),
            Language("typescript", "TypeScript", "ts"),
            Language("jsx", "JavaScript (React)", "jsx"),
            Language("tsx", "TypeScript (React)", "tsx"),
            Language("go", "Go", "golang"),
            Language("rust", "Rust", "rs"),
            Language("c", "C"),
            Language("cpp", "C++", "cpp", "cxx"),
            Language("csharp", "C#", "csharp", "cs", "dotnet"),
            Language("php", "PHP"),
            Language("ruby", "Ruby", "rb"),
            Language("swift", "Swift"),
            Language("xml", "HTML / XML", "svg", "xhtml"),
            Language("css", "CSS"),
            Language("yaml", "YAML", "yml"),
            Language("bash", "Shell", "bash", "sh", "zsh"),
            Language("ini", "Config", "ini", "properties", "conf"),
            Language("dockerfile", "Dockerfile", "docker", "container"),
            Language("diff", "Diff", "patch"),
            Language("graphql", "GraphQL", "gql"),
        )

    private val REST =
        listOf(
            Language("abap", "ABAP"),
            Language("ada", "Ada"),
            Language("agda", "Agda"),
            Language("apex", "Apex", "salesforce"),
            Language("apl", "APL"),
            Language("applescript", "AppleScript", "osascript"),
            Language("asciidoc", "AsciiDoc", "adoc"),
            Language("asm", "Assembly", "asm", "x86", "nasm"),
            Language("astro", "Astro"),
            Language("awk", "AWK"),
            Language("ballerina", "Ballerina"),
            Language("bat", "Batch", "bat", "cmd", "windows"),
            Language("bibtex", "BibTeX"),
            Language("bicep", "Bicep", "azure"),
            Language("cairo", "Cairo"),
            Language("clojure", "Clojure", "clj"),
            Language("cmake", "CMake"),
            Language("cobol", "COBOL"),
            Language("coffee", "CoffeeScript"),
            Language("common-lisp", "Common Lisp", "lisp"),
            Language("crystal", "Crystal"),
            Language("cue", "CUE"),
            Language("cypher", "Cypher", "neo4j"),
            Language("d", "D", "dlang"),
            Language("dart", "Dart", "flutter"),
            Language("elixir", "Elixir", "ex", "exs"),
            Language("elm", "Elm"),
            Language("dotenv", "Environment file", "env", "dotenv"),
            Language("erb", "ERB"),
            Language("erlang", "Erlang", "erl"),
            Language("fsharp", "F#", "fsharp", "fs"),
            Language("fish", "Fish"),
            Language("fortran-free-form", "Fortran", "f90"),
            Language("gdscript", "GDScript", "godot"),
            Language("gherkin", "Gherkin", "cucumber"),
            Language("gleam", "Gleam"),
            Language("glsl", "GLSL", "opengl", "shader"),
            Language("gnuplot", "Gnuplot"),
            Language("groovy", "Groovy", "gradle", "jenkinsfile"),
            Language("hack", "Hack"),
            Language("handlebars", "Handlebars", "hbs", "mustache"),
            Language("haskell", "Haskell", "hs"),
            Language("haxe", "Haxe"),
            Language("hcl", "HCL", "hashicorp"),
            Language("hlsl", "HLSL", "directx", "shader"),
            Language("http", "HTTP", "request"),
            Language("jinja", "Jinja", "django"),
            Language("jsonc", "JSON with comments", "jsonc"),
            Language("json5", "JSON5"),
            Language("jsonnet", "Jsonnet"),
            Language("julia", "Julia", "jl"),
            Language("just", "Just", "justfile"),
            Language("latex", "LaTeX", "tex"),
            Language("lean", "Lean", "lean4"),
            Language("less", "Less"),
            Language("liquid", "Liquid", "shopify"),
            Language("llvm", "LLVM IR"),
            Language("log", "Log", "logs"),
            Language("lua", "Lua"),
            Language("luau", "Luau", "roblox"),
            Language("make", "Makefile", "make"),
            Language("matlab", "MATLAB", "octave"),
            Language("mdx", "MDX"),
            Language("mermaid", "Mermaid", "diagram"),
            Language("mojo", "Mojo"),
            Language("move", "Move"),
            Language("nginx", "Nginx"),
            Language("nim", "Nim"),
            Language("nix", "Nix", "nixos"),
            Language("nushell", "Nushell", "nu"),
            Language("objective-c", "Objective-C", "objc"),
            Language("ocaml", "OCaml", "ml"),
            Language("odin", "Odin"),
            Language("openscad", "OpenSCAD", "scad"),
            Language("pascal", "Pascal", "delphi"),
            Language("perl", "Perl", "pl"),
            Language("plsql", "PL/SQL", "plsql", "oracle"),
            Language("powershell", "PowerShell", "ps1", "pwsh"),
            Language("prisma", "Prisma"),
            Language("prolog", "Prolog"),
            Language("proto", "Protocol Buffers", "protobuf", "proto", "grpc"),
            Language("pug", "Pug", "jade"),
            Language("puppet", "Puppet"),
            Language("purescript", "PureScript"),
            Language("r", "R", "rlang"),
            Language("racket", "Racket", "rkt"),
            Language("raku", "Raku", "perl6"),
            Language("razor", "Razor", "cshtml", "blazor"),
            Language("rescript", "ReScript"),
            Language("rst", "reStructuredText", "rst"),
            Language("coq", "Rocq", "coq"),
            Language("sas", "SAS"),
            Language("sass", "Sass"),
            Language("scala", "Scala"),
            Language("scheme", "Scheme"),
            Language("scss", "SCSS"),
            Language("smalltalk", "Smalltalk"),
            Language("solidity", "Solidity", "sol", "ethereum"),
            Language("sparql", "SPARQL"),
            Language("stata", "Stata"),
            Language("stylus", "Stylus"),
            Language("svelte", "Svelte"),
            Language("system-verilog", "SystemVerilog", "sv"),
            Language("tcl", "Tcl"),
            Language("terraform", "Terraform", "tf"),
            Language("toml", "TOML"),
            Language("twig", "Twig"),
            Language("typst", "Typst"),
            Language("v", "V", "vlang"),
            Language("vala", "Vala"),
            Language("verilog", "Verilog"),
            Language("vhdl", "VHDL"),
            Language("viml", "Vim script", "vim"),
            Language("vb", "Visual Basic", "vb", "vbnet"),
            Language("vue", "Vue"),
            Language("vyper", "Vyper"),
            Language("wasm", "WebAssembly", "wat", "wast"),
            Language("wgsl", "WGSL", "webgpu", "shader"),
            Language("wolfram", "Wolfram", "mathematica"),
            Language("zig", "Zig"),
        )

    /** What someone can switch a paste to when detection guesses wrong: the common ones first, the rest by name. */
    val ALL: List<Language> = COMMON + REST

    private val byId = ALL.associateBy { it.id }

    /** The ids of languages matching [query], best match first, with null for plain text. Everything if it's blank. */
    fun search(query: String): List<String?> {
        val wanted = query.trim().lowercase()
        val everything = listOf(PLAIN) + ALL
        return everything
            .mapNotNull { language -> language.rank(wanted)?.let { it to language } }
            .sortedBy { (rank, _) -> rank }
            .map { (_, language) -> language.id.takeUnless { language === PLAIN } }
    }

    private fun Language.rank(wanted: String): Int? {
        val names = listOf(name.lowercase(), id) + aliases
        return when {
            wanted.isEmpty() || wanted in names -> 0
            names.any { it.startsWith(wanted) } -> 1
            names.any { wanted in it } -> 2
            else -> null
        }
    }

    /** "SQL", "Kotlin", or "Text" for plain text. Unknown ids get a capitalized fallback rather than failing. */
    fun name(language: String?): String =
        when (language) {
            null -> "Text"

            // Stored by links made when Shell went by two ids.
            "shell" -> "Shell"

            else -> byId[language]?.name ?: language.replaceFirstChar { it.uppercase() }
        }
}
