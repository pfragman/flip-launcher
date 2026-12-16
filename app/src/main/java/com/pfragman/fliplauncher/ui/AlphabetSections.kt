package com.pfragman.fliplauncher.ui

/** A rail entry in the app list: everything, one starting letter, or apps not starting with A-Z. */
sealed class AppSection {
    data object All : AppSection()
    data class Letter(val value: Char) : AppSection()
    data object Rest : AppSection()
}

/** Pure rules for the letter rail, so they can be unit tested. */
object AlphabetSections {

    /** "All", then only the letters some app starts with, then "#" if any app starts otherwise. */
    fun sectionsFor(labels: List<String>): List<AppSection> {
        val letters = labels.mapNotNull(::letterOf).toSortedSet().map { AppSection.Letter(it) }
        val rest = if (labels.any { letterOf(it) == null }) listOf(AppSection.Rest) else emptyList()
        return listOf(AppSection.All) + letters + rest
    }

    fun matches(label: String, section: AppSection): Boolean = when (section) {
        AppSection.All -> true
        is AppSection.Letter -> letterOf(label) == section.value
        AppSection.Rest -> letterOf(label) == null
    }

    fun letterOf(label: String): Char? {
        return label.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' }
    }
}
