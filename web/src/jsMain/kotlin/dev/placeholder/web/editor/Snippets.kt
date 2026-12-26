package dev.placeholder.web.editor

/** A shape worth having ready. In [template], `#{name}` is a place to fill in, visited in order with Tab. */
class Snippet(
    val label: String,
    val detail: String,
    val template: String,
)

/** Ready-made shapes for the languages people paste most. */
object Snippets {
    private val JAVASCRIPT =
        listOf(
            Snippet("function", "function", "function #{name}(#{params}) {\n\t#{}\n}"),
            Snippet("arrow", "function", "const #{name} = (#{params}) => {\n\t#{}\n};"),
            Snippet("for", "of", "for (const #{item} of #{items}) {\n\t#{}\n}"),
            Snippet("if", "block", "if (#{condition}) {\n\t#{}\n}"),
            Snippet("class", "class", "class #{Name} {\n\tconstructor(#{params}) {\n\t\t#{}\n\t}\n}"),
            Snippet("try", "catch", "try {\n\t#{}\n} catch (error) {\n\t#{}\n}"),
            Snippet("import", "module", "import { #{name} } from \"#{module}\";"),
            Snippet("log", "print", "console.log(#{});"),
        )

    private val TYPESCRIPT =
        JAVASCRIPT +
            listOf(
                Snippet("interface", "type", "interface #{Name} {\n\t#{field}: #{type};\n}"),
                Snippet("type", "alias", "type #{Name} = #{type};"),
            )

    private val BY_LANGUAGE =
        mapOf(
            "sql" to
                listOf(
                    Snippet("select", "from, where", "SELECT #{columns}\nFROM #{table}\nWHERE #{condition};"),
                    Snippet("insert", "into, values", "INSERT INTO #{table} (#{columns})\nVALUES (#{values});"),
                    Snippet("update", "set, where", "UPDATE #{table}\nSET #{column} = #{value}\nWHERE #{condition};"),
                    Snippet("create table", "table", "CREATE TABLE #{name} (\n\t#{id} BIGINT PRIMARY KEY\n);"),
                    Snippet("join", "join, on", "JOIN #{table} ON #{condition}"),
                    Snippet("with", "query", "WITH #{name} AS (\n\t#{query}\n)\nSELECT * FROM #{name};"),
                ),
            "go" to
                listOf(
                    Snippet("func", "function", "func #{name}(#{params}) #{result} {\n\t#{}\n}"),
                    Snippet("iferr", "error check", "if err != nil {\n\treturn #{err}\n}"),
                    Snippet("for", "range", "for #{i}, #{v} := range #{items} {\n\t#{}\n}"),
                    Snippet("if", "block", "if #{condition} {\n\t#{}\n}"),
                    Snippet("struct", "type", "type #{Name} struct {\n\t#{}\n}"),
                    Snippet("main", "function", "func main() {\n\t#{}\n}"),
                ),
            "java" to
                listOf(
                    Snippet("class", "class", "public class #{Name} {\n\t#{}\n}"),
                    Snippet("main", "method", "public static void main(String[] args) {\n\t#{}\n}"),
                    Snippet("for", "loop", "for (int #{i} = 0; #{i} < #{n}; #{i}++) {\n\t#{}\n}"),
                    Snippet("foreach", "loop", "for (#{Type} #{item} : #{items}) {\n\t#{}\n}"),
                    Snippet("if", "block", "if (#{condition}) {\n\t#{}\n}"),
                    Snippet("try", "catch", "try {\n\t#{}\n} catch (#{Exception} e) {\n\t#{}\n}"),
                    Snippet("sout", "print", "System.out.println(#{});"),
                ),
            "c" to
                listOf(
                    Snippet("main", "function", "int main(void) {\n\t#{}\n\treturn 0;\n}"),
                    Snippet("for", "loop", "for (int #{i} = 0; #{i} < #{n}; #{i}++) {\n\t#{}\n}"),
                    Snippet("if", "block", "if (#{condition}) {\n\t#{}\n}"),
                    Snippet("while", "loop", "while (#{condition}) {\n\t#{}\n}"),
                    Snippet("struct", "type", "struct #{name} {\n\t#{}\n};"),
                    Snippet("include", "header", "#include <#{stdio}.h>"),
                    Snippet("printf", "print", "printf(\"#{}\\n\");"),
                ),
            "cpp" to
                listOf(
                    Snippet("main", "function", "int main() {\n\t#{}\n\treturn 0;\n}"),
                    Snippet("for", "loop", "for (int #{i} = 0; #{i} < #{n}; ++#{i}) {\n\t#{}\n}"),
                    Snippet("foreach", "loop", "for (const auto& #{item} : #{items}) {\n\t#{}\n}"),
                    Snippet("if", "block", "if (#{condition}) {\n\t#{}\n}"),
                    Snippet("class", "class", "class #{Name} {\npublic:\n\t#{}\n};"),
                    Snippet("cout", "print", "std::cout << #{} << \"\\n\";"),
                    Snippet("include", "header", "#include <#{vector}>"),
                ),
            "python" to
                listOf(
                    Snippet("def", "function", "def #{name}(#{params}):\n\t#{pass}"),
                    Snippet("class", "class", "class #{Name}:\n\tdef __init__(self, #{params}):\n\t\t#{pass}"),
                    Snippet("for", "loop", "for #{item} in #{items}:\n\t#{pass}"),
                    Snippet("if", "block", "if #{condition}:\n\t#{pass}"),
                    Snippet("ifmain", "entry point", "if __name__ == \"__main__\":\n\t#{main()}"),
                    Snippet("try", "except", "try:\n\t#{pass}\nexcept #{Exception} as e:\n\t#{raise}"),
                    Snippet("with", "block", "with #{open(path)} as #{f}:\n\t#{pass}"),
                ),
            "rust" to
                listOf(
                    Snippet("fn", "function", "fn #{name}(#{params}) {\n\t#{}\n}"),
                    Snippet("main", "function", "fn main() {\n\t#{}\n}"),
                    Snippet("struct", "type", "struct #{Name} {\n\t#{}\n}"),
                    Snippet("impl", "block", "impl #{Name} {\n\t#{}\n}"),
                    Snippet("match", "block", "match #{value} {\n\t#{pattern} => #{},\n}"),
                    Snippet("for", "loop", "for #{item} in #{items} {\n\t#{}\n}"),
                    Snippet("if", "block", "if #{condition} {\n\t#{}\n}"),
                    Snippet("test", "function", "#[test]\nfn #{name}() {\n\t#{}\n}"),
                    Snippet("println", "print", "println!(\"#{}\");"),
                ),
            "kotlin" to
                listOf(
                    Snippet("fun", "function", "fun #{name}(#{params}) {\n\t#{}\n}"),
                    Snippet("main", "function", "fun main() {\n\t#{}\n}"),
                    Snippet("class", "class", "class #{Name}(#{params}) {\n\t#{}\n}"),
                    Snippet("data class", "class", "data class #{Name}(\n\tval #{field}: #{Type},\n)"),
                    Snippet("for", "loop", "for (#{item} in #{items}) {\n\t#{}\n}"),
                    Snippet("if", "block", "if (#{condition}) {\n\t#{}\n}"),
                    Snippet("when", "block", "when (#{value}) {\n\t#{case} -> #{}\n\telse -> #{}\n}"),
                    Snippet("try", "catch", "try {\n\t#{}\n} catch (e: #{Exception}) {\n\t#{}\n}"),
                ),
            "javascript" to JAVASCRIPT,
            "jsx" to JAVASCRIPT,
            "typescript" to TYPESCRIPT,
            "tsx" to TYPESCRIPT,
        )

    fun of(language: String?): List<Snippet> = BY_LANGUAGE[language].orEmpty()
}
