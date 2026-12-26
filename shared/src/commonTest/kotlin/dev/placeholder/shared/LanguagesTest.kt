package dev.placeholder.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LanguagesTest {
    @Test
    fun everyIdCanBeStoredAndIsUsedOnce() {
        assertTrue(Languages.ALL.all { Rules.isLanguage(it.id) })
        assertEquals(
            emptyList(),
            Languages.ALL
                .groupBy { it.id }
                .filterValues { it.size > 1 }
                .keys
                .toList(),
        )
        assertEquals(
            emptyList(),
            Languages.ALL
                .groupBy { it.name }
                .filterValues { it.size > 1 }
                .keys
                .toList(),
        )
    }

    @Test
    fun aBlankSearchListsEverythingStartingWithPlainText() {
        val all = Languages.search(" ")
        assertEquals(Languages.ALL.size + 1, all.size)
        assertEquals(null, all.first())
    }

    @Test
    fun searchKnowsWhatPeopleCallThings() {
        assertEquals("csharp", Languages.search("c#").first())
        assertEquals("cpp", Languages.search("C++").first())
        assertEquals("python", Languages.search("py").first())
        assertEquals("go", Languages.search("golang").first())
        assertEquals("c", Languages.search("c").first())
        assertEquals("fsharp", Languages.search("f#").first())
        assertEquals(null, Languages.search("plain").first())
        assertEquals(emptyList(), Languages.search("no such language"))
    }
}
