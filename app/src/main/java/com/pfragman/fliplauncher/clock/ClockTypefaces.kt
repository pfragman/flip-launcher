package com.pfragman.fliplauncher.clock

import android.graphics.Typeface
import java.io.File

/**
 * Android has no user font folder; these families ship with every device.
 * A custom .ttf/.otf copied into app storage is offered on top of them.
 */
object ClockTypefaces {
    /** The regular system font, as on the stock home screen's clock. */
    const val DEFAULT_FAMILY = "sans-serif"
    const val CUSTOM = "custom"

    /** family name to label key; order is the cycle order in Settings. */
    val BUILT_IN: List<String> = listOf(
        "sans-serif",
        "sans-serif-light",
        "sans-serif-thin",
        "sans-serif-condensed",
        "serif",
        "monospace"
    )

    fun nextFamily(current: String, hasCustomFile: Boolean): String {
        val cycle = if (hasCustomFile) BUILT_IN + CUSTOM else BUILT_IN
        val index = cycle.indexOf(current)
        return cycle[(index + 1) % cycle.size]
    }

    fun resolve(settings: ClockSettings): Typeface {
        if (settings.fontFamily == CUSTOM) {
            loadFile(settings.customFontPath)?.let { return it }
        }
        val family = settings.fontFamily.takeIf { it in BUILT_IN } ?: DEFAULT_FAMILY
        return Typeface.create(family, Typeface.NORMAL)
    }

    /** The last font file loaded, reused while the file is unchanged; home asks for it on every visit. */
    @Volatile
    private var cachedFile: Pair<String, Typeface>? = null

    fun loadFile(path: String?): Typeface? {
        val file = path?.let(::File)?.takeIf { it.isFile } ?: return null
        val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}"
        cachedFile?.takeIf { it.first == key }?.let { return it.second }
        val typeface = runCatching { Typeface.createFromFile(file) }.getOrNull()
            // A broken file comes back as the default typeface rather than throwing; treat that as failure.
            ?.takeIf { it != Typeface.DEFAULT }
        cachedFile = typeface?.let { key to it }
        return typeface
    }
}
