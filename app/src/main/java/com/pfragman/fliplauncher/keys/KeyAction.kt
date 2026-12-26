package com.pfragman.fliplauncher.keys

import com.pfragman.fliplauncher.navigation.LauncherPageId

/** What a key does on the home screen. */
sealed interface KeyAction {
    data object Nothing : KeyAction

    /** An app by its exact entry, "package/class", because one package can have several. */
    data class App(val componentKey: String) : KeyAction
    data class Page(val page: LauncherPageId) : KeyAction
    data class Call(val name: String, val number: String) : KeyAction

    /** The dialer with [text] typed in. Only a built-in meaning, never stored. */
    data class Dial(val text: String) : KeyAction
    data object Contacts : KeyAction
    data object Camera : KeyAction

    companion object {
        private const val NOTHING = "none"
        private const val APP = "app:"
        private const val PAGE = "page:"
        private const val CALL = "call:"

        /** Null for actions that are only built-in meanings. */
        fun encode(action: KeyAction): String? = when (action) {
            Nothing -> NOTHING
            is App -> APP + action.componentKey
            is Page -> PAGE + action.page.name
            // The number comes first: it never holds a "|", a name might.
            is Call -> "$CALL${action.number.replace("|", "")}|${action.name}"
            is Dial, Contacts, Camera -> null
        }

        /** Null for text that means nothing here, so the key falls back to its built-in meaning. */
        fun decode(text: String?): KeyAction? = when {
            text == null -> null
            text == NOTHING -> Nothing
            text.startsWith(APP) -> text.removePrefix(APP).takeIf { "/" in it }?.let(::App)
            text.startsWith(PAGE) -> LauncherPageId.entries.firstOrNull { it.name == text.removePrefix(PAGE) }?.let(::Page)
            text.startsWith(CALL) -> {
                val number = text.removePrefix(CALL).substringBefore("|")
                val name = text.substringAfter("|", "")
                if (number.isBlank()) null else Call(name.ifBlank { number }, number)
            }
            else -> null
        }
    }
}
