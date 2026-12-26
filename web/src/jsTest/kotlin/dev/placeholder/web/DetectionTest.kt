package dev.placeholder.web

import kotlin.test.Test
import kotlin.test.assertEquals

/** What common snippets are taken for. Adding languages must not change these. */
class DetectionTest {
    private val samples: List<Pair<String?, String>> =
        listOf(
            "sql" to "SELECT id, name\nFROM users\nWHERE created_at > now() - interval '1 day'\nORDER BY name;",
            "json" to "{\"name\": \"x\", \"tags\": [1, 2, 3]}",
            "kotlin" to "data class User(val id: Long, val name: String)\n\nfun main() {\n    val users = listOf(User(1, \"a\"))\n    users.forEach { println(it.name) }\n}",
            "java" to "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"hi\");\n    }\n}",
            "python" to "def fib(n):\n    if n < 2:\n        return n\n    return fib(n - 1) + fib(n - 2)\n\nprint(fib(10))",
            "javascript" to "const sum = (items) => items.reduce((a, b) => a + b, 0);\nconsole.log(sum([1, 2, 3]));",
            "typescript" to "interface User {\n  id: number;\n  name: string;\n}\n\nexport const greet = (u: User): string => `hi \${u.name}`;",
            "go" to "package main\n\nimport \"fmt\"\n\nfunc main() {\n\tfmt.Println(\"hi\")\n}",
            "rust" to "fn main() {\n    let mut v: Vec<i32> = Vec::new();\n    v.push(1);\n    println!(\"{:?}\", v);\n}",
            "c" to "#include <stdio.h>\n\nint main(void) {\n    printf(\"hi\\n\");\n    return 0;\n}",
            "cpp" to "#include <iostream>\n#include <vector>\n\nint main() {\n    std::vector<int> v{1, 2};\n    std::cout << v.size() << std::endl;\n}",
            "csharp" to "using System;\n\nnamespace App\n{\n    class Program\n    {\n        static void Main(string[] args)\n        {\n            Console.WriteLine(\"hi\");\n        }\n    }\n}",
            "xml" to "<!doctype html>\n<html>\n  <body><p class=\"a\">hi</p></body>\n</html>",
            "bash" to "git commit -m \"fix\" && git push",
            "markdown" to "# Title\n\n- one\n- two\n",
            null to "If we ship on Friday, use the new one. It is better for everyone involved.",
            "yaml" to "services:\n  web:\n    image: nginx:latest\n    ports:\n      - \"80:80\"",
            "ruby" to "class Greeter\n  attr_reader :name\n\n  def initialize(name)\n    @name = name\n  end\n\n  def greet\n    puts \"hi #{@name}\"\n  end\nend",
            "php" to "<?php\n\$items = [1, 2];\nforeach (\$items as \$i) {\n    echo \$i;\n}",
            "swift" to "import Foundation\n\nstruct User {\n    let name: String\n}\n\nfunc greet(_ user: User) -> String {\n    guard !user.name.isEmpty else { return \"\" }\n    return \"hi \\(user.name)\"\n}",
        )

    @Test
    fun report() {
        val wrong =
            samples.mapNotNull { (expected, code) ->
                val found = detect(code)?.language
                "$expected->$found".takeIf { found != expected }
            }
        assertEquals("", wrong.joinToString(), "misdetected")
    }
}
