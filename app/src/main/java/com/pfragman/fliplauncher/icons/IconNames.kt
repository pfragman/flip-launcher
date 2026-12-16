package com.pfragman.fliplauncher.icons

import java.util.Locale

/** How the icon picker lists a pack's drawables. Pure, so it can be unit tested. */
object IconNames {
    /** [names] with the first [suggested] being likely matches for the app, the rest in A-Z order. */
    class Ordered(val names: List<String>, val suggested: Int)

    private val GENERIC_WORDS = setOf(
        "com", "org", "net", "app", "apps", "android", "google", "mobile", "main", "activity", "launcher", "the"
    )
    private const val MIN_WORD_LENGTH = 3

    /**
     * Puts the pack's own icon for the app ([mapped]) first, then icons whose name contains a word
     * of the app's name or package, then everything else alphabetically.
     */
    fun ordered(all: Collection<String>, mapped: String?, appLabel: String, packageName: String): Ordered {
        val sorted = all.distinct().sortedBy { it.lowercase(Locale.ROOT) }
        val words = wordsOf(appLabel) + wordsOf(packageName)
        val first = sorted.filter { it == mapped }
        val matching = sorted.filter { name -> name != mapped && words.any { it in name.lowercase(Locale.ROOT) } }
        val taken = (first + matching).toSet()
        return Ordered(first + matching + sorted.filter { it !in taken }, taken.size)
    }

    private fun wordsOf(text: String): Set<String> {
        return text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= MIN_WORD_LENGTH && it !in GENERIC_WORDS }
            .toSet()
    }

    /**
     * Keypad jump in the A-Z part of the list (from [start]): the first icon of the next of the
     * key's [letters] after [from], so pressing 2 again goes A, B, C and around.
     */
    fun nextLetterStart(names: List<String>, from: Int, letters: String, start: Int): Int? {
        val starts = letters.mapNotNull { letter ->
            (start until names.size).firstOrNull { names[it].firstOrNull()?.uppercaseChar() == letter }
        }.sorted()
        return starts.firstOrNull { it > from } ?: starts.firstOrNull()
    }

    /** "ic_google_maps" reads as "ic google maps" under the grid. */
    fun readable(name: String): String = name.replace('_', ' ').trim()
}
