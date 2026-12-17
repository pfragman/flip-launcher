package com.pfragman.fliplauncher.wallpaper

enum class WallpaperOrder {
    IN_ORDER,
    SHUFFLE;

    fun next(): WallpaperOrder = entries[(ordinal + 1) % entries.size]
}

enum class WallpaperFit {
    /** Crop to cover the whole screen. */
    FILL,

    /** Show the whole picture, with the plain background around it. */
    FIT;

    fun next(): WallpaperFit = entries[(ordinal + 1) % entries.size]
}

/** How the wallpaper is shown and how often a folder rotates; persisted in SettingsRepository. */
data class WallpaperOptions(
    val intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val order: WallpaperOrder = WallpaperOrder.IN_ORDER,
    val fit: WallpaperFit = WallpaperFit.FILL,
    /** How dark the black scrim over the picture is, so white text stays readable; 0 is none. */
    val dimPercent: Int = 0
) {
    /** The scrim as a color, or null when there is none to draw. */
    val dimColor: Int? get() = dimPercent.coerceIn(0, MAX_DIM_PERCENT).takeIf { it > 0 }?.let { (it * 255 / 100) shl 24 }

    val rotatesOnHomeOpen: Boolean get() = intervalMinutes == ON_HOME_OPEN

    companion object {
        /** Interval value meaning "a new picture each time the home screen comes back", put up while it is out of sight. */
        const val ON_HOME_OPEN = 0

        /** Interval value meaning "only when the user asks for the next picture". */
        const val NEVER = -1
        const val DEFAULT_INTERVAL_MINUTES = 60
        const val MAX_DIM_PERCENT = 80
        const val DIM_STEP_PERCENT = 5

        /** The strength stored by versions that only knew four strengths. */
        fun dimPercentOfLegacy(name: String?): Int? = when (name) {
            "OFF" -> 0
            "LIGHT" -> 15
            "MEDIUM" -> 30
            "STRONG" -> 50
            else -> null
        }
        val INTERVAL_CHOICES = listOf(ON_HOME_OPEN, 1, 5, 15, 30, 60, 180, 360, 720, 1440, NEVER)

        fun nextInterval(current: Int): Int {
            val index = INTERVAL_CHOICES.indexOf(current)
            return INTERVAL_CHOICES[(index + 1) % INTERVAL_CHOICES.size]
        }
    }
}
