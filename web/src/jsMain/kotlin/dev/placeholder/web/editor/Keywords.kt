package dev.placeholder.web.editor

import dev.placeholder.web.HighlightJs
import dev.placeholder.web.HighlightJsLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlin.js.Promise

private external interface HighlightJsModule {
    @JsName("default")
    val library: HighlightJsLibrary
}

/** Every language highlight.js has. Its common ones are part of the site's script already; this is for the rest. */
private fun importAllLanguages(): Promise<HighlightJsModule> = js("import('highlight.js')")

/**
 * Each language's keywords and built-in names. highlight.js keeps these up to date for most languages, so they're read
 * from its definitions; [OWN] fills in the ones it doesn't have or leaves too short to be useful.
 */
object Keywords {
    private val SEPARATOR = Regex("\\s+")
    private val WORD = Regex("[A-Za-z_$#@][\\w$?!.-]*")

    /** Languages highlight.js knows by another name, or by a close relative's. */
    private val KNOWN_AS =
        mapOf(
            "objective-c" to "objectivec",
            "fortran-free-form" to "fortran",
            "common-lisp" to "lisp",
            "viml" to "vim",
            "wolfram" to "mathematica",
            "system-verilog" to "verilog",
            "asm" to "x86asm",
            "vb" to "vbnet",
            "svelte" to "javascript",
            "vue" to "javascript",
            "astro" to "javascript",
            "jsx" to "javascript",
            "tsx" to "typescript",
            "hack" to "php",
            "luau" to "lua",
            "plsql" to "sql",
            "mojo" to "python",
            "raku" to "perl",
            "razor" to "csharp",
            "apex" to "java",
            "hlsl" to "glsl",
            "wgsl" to "glsl",
            "purescript" to "haskell",
        )

    private val OWN =
        mapOf(
            "json" to
                "true false null",
            "gleam" to
                "as assert auto case const echo external fn if import let opaque panic pub todo type use Ok Error " +
                "Nil True False Int Float String Bool List Result BitArray",
            "zig" to
                "addrspace align allowzero and anyframe anytype asm async await break callconv catch comptime " +
                "const continue defer else enum errdefer error export extern fn for if inline noalias noinline " +
                "nosuspend opaque or orelse packed pub resume return struct suspend switch test threadlocal try " +
                "union unreachable usingnamespace var volatile while bool void noreturn type anyerror " +
                "comptime_int comptime_float u8 u16 u32 u64 usize i8 i16 i32 i64 isize f32 f64 true false null " +
                "undefined",
            "solidity" to
                "abstract address anonymous assembly bool break bytes bytes32 calldata case catch constant " +
                "constructor continue contract delete do else emit enum error event external fallback final for " +
                "function if immutable import indexed interface internal int256 is library mapping memory " +
                "modifier new override payable pragma private public pure receive return returns require revert " +
                "storage string struct super this try uint uint256 unchecked using view virtual while msg block " +
                "tx true false",
            "racket" to
                "define lambda let let* letrec if cond else case when unless begin set! quote quasiquote unquote " +
                "and or not require provide module struct match for for/list for/fold in-range in-list define- " +
                "syntax syntax-rules list cons car cdr first rest empty null map filter foldl foldr append " +
                "reverse length vector hash hash-ref hash-set display displayln printf error raise with-handlers",
            "scheme" to
                "define lambda let let* letrec if cond else case begin set! quote quasiquote unquote and or not " +
                "do delay define-syntax syntax-rules list cons car cdr null? pair? map for-each append reverse " +
                "length vector display newline call/cc apply eq? equal?",
            "clojure" to
                "def defn defn- defmacro defprotocol defrecord deftype defmulti defmethod let letfn fn if if-let " +
                "if-not when when-let when-not cond condp case do loop recur for doseq dotimes ns require import " +
                "throw try catch finally map filter reduce into assoc dissoc update get get-in assoc-in update-in " +
                "conj first rest nil true false atom swap! reset! deref println str",
            "terraform" to
                "resource data variable output module provider terraform locals moved import backend " +
                "required_providers required_version for_each count depends_on lifecycle dynamic content source " +
                "version type default description sensitive validation condition string number bool list map set " +
                "object any true false null var local each self",
            "hcl" to
                "for in if else endif endfor true false null string number bool list map set object any",
            "prisma" to
                "model enum type datasource generator provider url String Int Float Boolean DateTime Json Decimal " +
                "BigInt Bytes autoincrement cuid uuid now references fields onDelete onUpdate Cascade",
            "odin" to
                "package import proc struct union enum bit_set map dynamic distinct using when if else for switch " +
                "case in not_in do defer return break continue fallthrough where foreign or_else or_return cast " +
                "transmute auto_cast context int uint f32 f64 bool string rune rawptr true false nil",
            "move" to
                "module script use fun public entry struct has copy drop store key let mut if else while loop " +
                "return abort assert const friend native move acquires u8 u64 u128 u256 bool address vector " +
                "signer true false",
            "fish" to
                "function end if else switch case for in while begin and or not return break continue set " +
                "set_color echo test string math count contains status source argparse command builtin eval exec",
            "nushell" to
                "def let mut const if else match for while loop break continue return use module export alias " +
                "each where select get insert update reject sort-by group-by open save ls cd echo print into from " +
                "to str",
            "css" to
                "align-items background background-color border border-radius box-shadow color cursor display " +
                "flex flex-direction font-family font-size font-weight gap grid grid-template-columns height " +
                "justify-content letter-spacing line-height margin max-height max-width min-height min-width " +
                "opacity outline overflow padding pointer-events position text-align text-decoration text- " +
                "transform top transform transition visibility white-space width z-index absolute relative fixed " +
                "sticky block inline-block none auto inherit initial center space-between",
        )

    /** What highlight.js colors by other means than its keyword list, and so leaves out of it. */
    private val ALSO =
        mapOf(
            "java" to
                "class interface record extends implements new return throw else String Integer Long Boolean " +
                "Double List Map Set ArrayList HashMap Optional Math System Override",
            "cpp" to
                "string unique_ptr shared_ptr make_unique make_shared",
            "python" to
                "self append items join split",
            "php" to
                "function",
            "ruby" to
                "def puts require require_relative",
            "elixir" to
                "def defp defmodule defmacro defstruct defprotocol defimpl end Enum Map String List Stream " +
                "GenServer IO",
            "lua" to
                "function",
            "r" to
                "library data.frame",
            "julia" to
                "struct",
            "powershell" to
                "function",
            "dart" to
                "Widget BuildContext StatelessWidget StatefulWidget List Map Future Stream",
        )

    suspend fun of(language: String?): Set<String> {
        if (language == null) return emptySet()
        // A stylesheet is a stylesheet: the properties are the same in each.
        val own = OWN[language] ?: OWN["css"].takeIf { language in setOf("scss", "less", "sass", "stylus") }
        if (own != null) return own.split(' ').toSet()
        val id = KNOWN_AS[language] ?: language
        val definition = (HighlightJs.getLanguage(id) ?: fromAll(id)) ?: return emptySet()
        return wordsIn(definition.rawDefinition().keywords).toSet() +
            ALSO[language].orEmpty().split(' ').filter(WORD::matches)
    }

    private suspend fun fromAll(id: String) =
        try {
            importAllLanguages().await().library.getLanguage(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            console.warn("No keyword suggestions for $id", e)
            null
        }

    /** highlight.js writes keywords as text, as a list, or as an object of either, and may add a weight ("for|0"). */
    private fun wordsIn(keywords: dynamic): List<String> =
        when {
            keywords == null -> {
                emptyList()
            }

            jsTypeOf(keywords) == "string" -> {
                keywords
                    .unsafeCast<String>()
                    .split(SEPARATOR)
                    .map { it.substringBefore('|') }
                    .filter(WORD::matches)
            }

            js("Array.isArray")(keywords).unsafeCast<Boolean>() -> {
                keywords.unsafeCast<Array<String>>().flatMap { wordsIn(it) }
            }

            jsTypeOf(keywords) == "object" -> {
                val groups = js("Object.keys")(keywords).unsafeCast<Array<String>>()
                groups.filter { it != "\$pattern" }.flatMap { wordsIn(keywords[it]) }
            }

            else -> {
                emptyList()
            }
        }
}
