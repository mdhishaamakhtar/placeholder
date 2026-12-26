package dev.placeholder.web.highlight

/**
 * The parts of code that get their own look, each with a class in styles.css. Grammars name what they find in far
 * more detail; [scopes] are the names that count as this part. The longest matching name wins, so a general one here
 * ("keyword") and an exception elsewhere ("keyword.operator") don't conflict.
 */
enum class Role(
    vararg val scopes: String,
) {
    KEYWORD(
        "keyword",
        "storage",
        "constant.language",
        "variable.language",
        "entity.name.tag",
        "keyword.operator.expression",
        "keyword.operator.new",
        "keyword.operator.logical.python",
        "keyword.operator.word",
        "keyword.operator.wordlike",
        "keyword.operator.instanceof",
        "keyword.operator.sizeof",
        "punctuation.definition.keyword",
    ),
    STRING(
        "string",
        "constant.character",
        "punctuation.definition.string",
        "markup.deleted",
        "punctuation.definition.deleted",
    ),
    NUMBER("constant.numeric", "constant.other.symbol", "constant.other.color"),
    COMMENT("comment", "punctuation.definition.comment", "string.quoted.docstring", "markup.quote"),
    TYPE(
        "entity.name.type",
        "entity.name.class",
        "entity.name.namespace",
        "entity.other.inherited-class",
        "support.type",
        "support.class",
        "storage.type.java",
        "storage.type.generic.java",
        "storage.type.object.array.java",
        "entity.other.attribute-name.class",
        "entity.other.attribute-name.id",
    ),
    FUNCTION(
        "entity.name.function",
        "support.function",
        "variable.function",
        "meta.function-call.generic",
        "entity.name.section",
        "markup.heading",
        "punctuation.definition.heading",
        "markup.inserted",
        "punctuation.definition.inserted",
    ),
    ATTRIBUTE(
        "support.type.property-name",
        "punctuation.support.type.property-name",
        "entity.other.attribute-name",
        "entity.name.tag.yaml",
        "variable.other.property",
        "variable.other.object.property",
        "meta.object-literal.key",
        "keyword.other.definition.ini",
    ),
    META(
        "meta.preprocessor",
        "keyword.control.directive",
        "punctuation.definition.directive",
        "storage.type.annotation",
        "punctuation.definition.annotation",
        "entity.name.function.decorator",
        "punctuation.definition.decorator",
        "meta.diff",
        "punctuation.definition.range.diff",
    ),
    PUNCTUATION("punctuation", "keyword.operator", "meta.brace", "storage.type.function.arrow"),

    /** Code inside a string, like the `${name}` in a template: ordinary code again, not string. */
    PLAIN("meta.template.expression", "meta.interpolation", "meta.embedded"),

    // What only prose in Markdown has.
    BULLET("punctuation.definition.list.begin", "markup.inline.raw", "punctuation.definition.raw"),
    STRONG("markup.bold", "punctuation.definition.bold"),
    EMPHASIS("markup.italic", "punctuation.definition.italic"),
    LINK("markup.underline.link"),
    ;

    val cssClass: String = "syn-${name.lowercase()}"
}
