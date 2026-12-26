package dev.placeholder.web.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.placeholder.shared.Languages
import kotlinx.browser.document
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul
import org.w3c.dom.HTMLElement
import org.w3c.dom.NEAREST
import org.w3c.dom.Node
import org.w3c.dom.ScrollIntoViewOptions
import org.w3c.dom.ScrollLogicalPosition
import org.w3c.dom.events.Event

/**
 * The language of a paste, and a menu to correct it. It looks like [ChoiceMenu], with a field to find one of the many
 * languages by typing. That field has the keyboard while the menu is open: arrows move the highlight, Enter chooses,
 * Escape goes back.
 */
@Composable
fun LanguageMenu(
    value: String?,
    onChange: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var active by remember { mutableIntStateOf(0) }
    var root by remember { mutableStateOf<HTMLElement?>(null) }
    var trigger by remember { mutableStateOf<HTMLElement?>(null) }
    var field by remember { mutableStateOf<HTMLElement?>(null) }
    val options = remember(query) { Languages.search(query) }

    fun openMenu() {
        query = ""
        active = Languages.search("").indexOf(value).coerceAtLeast(0)
        open = true
    }

    fun close() {
        open = false
        trigger?.focus()
    }

    fun choose(index: Int) {
        val language = options.getOrElse(index) { return }
        onChange(language)
        close()
    }

    LaunchedEffect(open) { if (open) field?.focus() }

    LaunchedEffect(open, active, options) {
        if (open) {
            document
                .getElementById("language-option-$active")
                ?.scrollIntoView(ScrollIntoViewOptions(block = ScrollLogicalPosition.NEAREST))
        }
    }

    DisposableEffect(open) {
        val listener: (Event) -> Unit = { event ->
            val target = event.target as? Node
            if (open && target != null && root?.contains(target) == false) open = false
        }
        document.addEventListener("pointerdown", listener)
        onDispose { document.removeEventListener("pointerdown", listener) }
    }

    Span({
        classes("menu")
        ref { element ->
            root = element
            onDispose { root = null }
        }
    }) {
        Button({
            classes("act", "menu-trigger")
            attr("type", "button")
            attr("aria-haspopup", "listbox")
            attr("aria-expanded", open.toString())
            attr("aria-label", "Language: ${Languages.name(value)}")
            onClick { if (open) close() else openMenu() }
            ref { element ->
                trigger = element
                onDispose { trigger = null }
            }
        }) { Text(Languages.name(value)) }

        Div({
            classes("menu-list", "menu-search", "start")
            attr("data-open", open.toString())
        }) {
            Ul({
                id("language-list")
                attr("role", "listbox")
                attr("aria-label", "Language")
            }) {
                options.forEachIndexed { index, language ->
                    Li({
                        id("language-option-$index")
                        attr("role", "option")
                        attr("aria-selected", (language == value).toString())
                        if (index == active) classes("active")
                        onMouseMove { active = index }
                        // Keep the keyboard in the field when choosing with the mouse.
                        onMouseDown { it.preventDefault() }
                        onClick { choose(index) }
                    }) { Text(Languages.name(language)) }
                }
            }
            if (options.isEmpty()) Div({ classes("menu-none") }) { Text("No language by that name") }
            Input(InputType.Text) {
                value(query)
                attr("role", "combobox")
                attr("aria-label", "Find a language")
                attr("aria-autocomplete", "list")
                attr("aria-controls", "language-list")
                attr("aria-expanded", open.toString())
                if (options.isNotEmpty()) attr("aria-activedescendant", "language-option-$active")
                attr("placeholder", "Find a language")
                attr("autocomplete", "off")
                attr("autocapitalize", "off")
                attr("spellcheck", "false")
                onInput {
                    query = it.value
                    active = 0
                }
                onKeyDown {
                    when (it.key) {
                        "ArrowDown" -> {
                            active = (active + 1).coerceAtMost(options.lastIndex.coerceAtLeast(0))
                        }

                        "ArrowUp" -> {
                            active = (active - 1).coerceAtLeast(0)
                        }

                        "Enter" -> {
                            choose(active)
                        }

                        "Escape" -> {
                            close()
                        }

                        "Tab" -> {
                            open = false
                            return@onKeyDown
                        }

                        else -> {
                            return@onKeyDown
                        }
                    }
                    it.preventDefault()
                }
                ref { element ->
                    field = element
                    onDispose { field = null }
                }
            }
        }
    }
}
