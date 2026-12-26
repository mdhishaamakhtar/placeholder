package dev.placeholder.web

import dev.placeholder.shared.Languages
import dev.placeholder.shared.Rules
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** What the composer thinks the paste is. */
data class Detection(
    val language: String?,
    val isLink: Boolean,
) {
    val label: String get() =
        when {
            isLink -> "Link"
            else -> Languages.name(language)
        }

    /** The language name the server's formatter understands, if it can format this at all. */
    fun prettifyAs(content: String): String? =
        when (language) {
            "xml" -> if (looksLikeHtml(content)) "html" else "xml"
            in Rules.PRETTIFIABLE -> language
            else -> null
        }
}

/** An XML paste that is really a web page, or a piece of one. */
fun looksLikeHtml(content: String): Boolean = HTML_HINT.containsMatchIn(content)

private val HTML_HINT =
    Regex("<!doctype|<html|<(div|span|p|a|body|head|section|main|ul|li|img|button)[\\s>]", RegexOption.IGNORE_CASE)

private val SUBSET =
    arrayOf(
        "sql",
        "json",
        "kotlin",
        "java",
        "python",
        "javascript",
        "typescript",
        "xml",
        "css",
        "bash",
        "go",
        "rust",
        "yaml",
        "markdown",
        "c",
        "cpp",
        "csharp",
        "php",
        "ruby",
        "swift",
        "ini",
        "diff",
        "graphql",
    )

private const val MIN_RELEVANCE = 6
private const val SAMPLE_CHARS = 6000

fun detect(content: String): Detection? {
    if (content.isBlank()) return null
    if (Rules.asLink(content) != null) return Detection(null, isLink = true)
    if (looksLikeJson(content)) return Detection("json", isLink = false)
    // Checked before highlight.js, which happily scores English words like "let", "use", and "for" as code.
    if (looksLikeProse(content)) return Detection(null, isLink = false)
    signature(content.take(SAMPLE_CHARS))?.let { return Detection(it, isLink = false) }
    val result = HighlightJs.highlightAuto(content.take(SAMPLE_CHARS), SUBSET)
    val language = result.language?.takeIf { result.relevance >= MIN_RELEVANCE } ?: startsLike(content)
    return Detection(language, isLink = false)
}

private val SQL_START = Regex("^(select|insert|update|delete|with|create|alter|drop)\\b", RegexOption.IGNORE_CASE)
private val MARKDOWN_LINE = Regex("^(#{1,6} |[-*+] |\\d+\\. |> )", RegexOption.MULTILINE)
private val SHELL_START =
    Regex("^(\\$ )?(sudo|git|npm|npx|yarn|pnpm|bun|docker|kubectl|curl|wget|cd|ls|echo|brew|ssh|make|\\./)")

private fun has(pattern: String) = Regex(pattern, RegexOption.MULTILINE)

/**
 * Lines only one language writes, tried in order before highlight.js, which guesses from how many keywords match and
 * so confuses languages that share most of theirs. Keep each one something that can't be read as anything else.
 */
private val SIGNATURES: List<Pair<Regex, String>> =
    listOf(
        has("^#!.*\\b(ba|z|k)?sh\\b") to "bash",
        has("^#!.*\\bpython") to "python",
        has("^#!.*\\b(node|deno|bun)\\b") to "javascript",
        has("^#!.*\\bruby") to "ruby",
        has("^#!.*\\bperl") to "perl",
        has("^<\\?php") to "php",
        has("^#lang racket") to "racket",
        has("^\\s*defmodule [\\w.]+ do$") to "elixir",
        has("@import\\(\"\\w[\\w./]*\"\\)") to "zig",
        has("^import gleam/|^pub fn .*\\) -> .*\\{$[\\s\\S]*\\|> ") to "gleam",
        has("^-module\\(\\w+\\)\\.") to "erlang",
        has("^pragma solidity ") to "solidity",
        has("^import '(dart|package):") to "dart",
        has("^FROM \\S+[\\s\\S]*^(RUN|COPY|CMD|ENTRYPOINT|WORKDIR) ") to "dockerfile",
        has("^(resource|data) \"\\w+\" \"[\\w-]+\" \\{") to "terraform",
        has("^\\w[\\w']* :: .*(->|IO )|^import qualified |^module [\\w.]+( \\(.*\\))? where") to "haskell",
        has("^let rec .*=$|^let .* = function$|;;$") to "ocaml",
        has("^\\[<EntryPoint>\\]|^let .* =$[\\s\\S]*\\|> |^\\s*printfn \"") to "fsharp",
        has("^\\(ns [\\w.-]+|^\\(defn ") to "clojure",
        has("^object \\w+ (extends App )?\\{|def main\\(args: Array\\[String\\]\\)|^case class ") to "scala",
        has("^local function |^local \\w+ = require") to "lua",
        has("^use strict;|^my [\$@%]\\w+ =") to "perl",
        has("^\\w[\\w.]* <- (function\\(|c\\(|data\\.frame\\()|^library\\(\\w+\\)") to "r",
        has("std::|^using namespace ") to "cpp",
        has("^using [A-Z][\\w.]*;|^namespace [A-Z][\\w.]*;?$") to "csharp",
        has("^import java[x]?\\.|public static void main\\(|System\\.out\\.print") to "java",
        has("^package \\w+$[\\s\\S]*^(import|func|type|var|const) ") to "go",
        has("^\\s*fn \\w+[\\s\\S]*(\\blet mut\\b|println!\\(|-> \\w)") to "rust",
        has("^(data class|suspend fun|fun) .*[{=]$|^\\s*fun main\\(") to "kotlin",
        has("^\\s*(async )?def \\w+\\(.*\\).*:$|^from [\\w.]+ import |^if __name__ == |^\\s*elif .*:$") to "python",
        has("^\\s*(export )?(interface|type) \\w+ (=|\\{)[\\s\\S]*: |\\w: (string|number|boolean|any)\\b") to
            "typescript",
        has("^\\s*(const|let|var) [\\w{}\\[\\], ]+ = .*(=>|require\\(|await )|\\bconsole\\.log\\(") to "javascript",
        has("^[.#@]?[\\w-][^;]*\\{\\s*$\\n^\\s+[\\w-]+: [^;{]+;$") to "css",
        has("^[\\w-]+:\\s*$\\n(^ +(- )?[\\w-]+:( |$).*\\n?)+") to "yaml",
    )

/** C and C++ both start with their headers. What only C++ has tells them apart. */
private val CPP_ONLY = has("std::|^using namespace |^\\s*(class|template|namespace)\\b|#include <\\w+>\\s*$")
private val INCLUDE = has("^#include [<\"]")

private fun signature(content: String): String? {
    if (INCLUDE.containsMatchIn(content)) return if (CPP_ONLY.containsMatchIn(content)) "cpp" else "c"
    return SIGNATURES.firstOrNull { (pattern, _) -> pattern.containsMatchIn(content) }?.second
}

/** One-liners give highlight.js too little to go on; how the line starts is often enough. */
private fun startsLike(content: String): String? {
    val first = content.trimStart()
    return when {
        SQL_START.containsMatchIn(first) -> "sql"

        SHELL_START.containsMatchIn(first) -> "bash"

        // A heading, or a couple of list or quote lines, is Markdown.
        first.startsWith("#") && MARKDOWN_LINE.containsMatchIn(first) -> "markdown"

        MARKDOWN_LINE.findAll(content).count() >= 2 -> "markdown"

        else -> null
    }
}

private const val CODE_SYMBOLS = "{}[]();=<>/\\|&*_`$#@^~%+"
private val SENTENCE_BREAK = Regex("[a-z][.!?]\\s+[A-Z]")
private val SENTENCE_END = Regex("[A-Za-z][.!?][\"')]?$")

// Case-sensitive on purpose: code keywords are lowercase (SQL is often all caps), while a sentence like
// "If we ship Friday" or "Use the new one" starts with a capital.
private val CODE_START =
    Regex(
        "^(select|insert|update|delete|with|create|alter|drop|import|package|from|def|class|fun|val|var|let|const|" +
            "function|func|fn|pub|use|impl|struct|enum|interface|type|export|return|if|for|while|sudo|git|npm|" +
            "docker|kubectl|curl|cd|ls|echo|SELECT|INSERT|UPDATE|DELETE|WITH|CREATE|ALTER|DROP)\\b|^#include|^#!",
    )

/**
 * Natural language: plenty of words, sentence punctuation, and almost none of the symbols code is made of.
 * Dictated or written notes land here even when every word is also a keyword in some language.
 */
private fun looksLikeProse(content: String): Boolean {
    val text = content.trim()
    val words = text.split(Regex("\\s+")).size
    if (words < 6) return false
    val visible = text.count { !it.isWhitespace() }
    val symbols = text.count { it in CODE_SYMBOLS }
    val density = symbols.toDouble() / visible
    if (density >= 0.02 || CODE_START.containsMatchIn(text)) return false
    val averageLine = text.length / text.lines().size
    return SENTENCE_END.containsMatchIn(text) || SENTENCE_BREAK.containsMatchIn(text) || averageLine > 80
}

private fun looksLikeJson(content: String): Boolean {
    val trimmed = content.trim()
    if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) return false
    val parsed =
        try {
            Json.parseToJsonElement(trimmed)
        } catch (_: SerializationException) {
            return false
        }
    return parsed is JsonObject || parsed is JsonArray
}
