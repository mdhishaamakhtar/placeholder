# 0011. CodeMirror for editing, Shiki for color

## Problem

The editor was a text field with a colored copy behind it. Tab left the field, nothing completed, and 24 languages were offered. People paste many more than that, and expect the editor to behave like one.

## Decision

- **CodeMirror 6 edits.** It handles keys, undo, selection, brackets, search, and drawing only the lines on screen. It's used through typed Kotlin externals.
- **Shiki colors**, in the editor and on a link's page alike, with the grammars VS Code uses. CodeMirror's own language packages have no maintained Zig, and highlight.js has no Zig, Gleam or Solidity. One source for both places also means code never changes color when it's shared.
- **highlight.js stays** for guessing a paste's language and for keyword lists, which Shiki doesn't have.
- **Everything new is downloaded when needed.** The site's script grew by 22 KB compressed. The editor arrives on `/new`, the highlighter on pages with code, and each grammar with the first code that needs it. Until then, and if a download fails, there's a plain text field or uncolored code.

Shiki runs its patterns on the browser's own regular expressions rather than on WebAssembly, so the content security policy is unchanged.

## Consequences

- Shiki is slower than highlight.js: about 3 seconds for 500 KB of TypeScript. The editor reads only down to what's on screen, and both places work in slices of a few milliseconds, so neither freezes.
- CodeMirror's language-aware features (folding, completing a variable by its scope) aren't available, since it never parses the code. Suggestions are keywords, ready-made shapes, and words in the text.
- The built site is 13 MB instead of 1.3 MB, nearly all of it grammars that are downloaded one at a time.
- A language needs a maintained grammar in Shiki to be offered. Cangjie, which LeetCode has, doesn't have one yet.
