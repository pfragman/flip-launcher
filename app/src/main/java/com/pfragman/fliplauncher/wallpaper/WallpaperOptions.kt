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

/** Black scrim drawn over the picture so white text stays readable. */
enum class WallpaperDim(val alpha: Int) {
    OFF(0x00),
    LIGHT(0x26),
    MEDIUM(0x4D),
    STRONG(0x80);

    val scrimColor: Int get() = alpha shl 24

    fun next(): WallpaperDim = entries[(ordinal + 1) % entries.size]
}

/** How the wallpaper is shown and how often a folder rotates; persisted in SettingsRepository. */
data class WallpaperOptions(
    val intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val order: WallpaperOrder = WallpaperOrder.IN_ORDER,
    val fit: WallpaperFit = WallpaperFit.FILL,
    val dim: WallpaperDim = WallpaperDim.OFF
) {
    val rotatesOnHomeOpen: Boolean get() = intervalMinutes == ON_HOME_OPEN

    companion object {
        /** Interval value meaning "change each time the home screen opens" instead of on a timer. */
        const val ON_HOME_OPEN = 0

        /** Interval value meaning "only when the user asks for the next picture". */
        const val NEVER = -1
        const val DEFAULT_INTERVAL_MINUTES = 60
        val INTERVAL_CHOICES = listOf(ON_HOME_OPEN, 1, 5, 15, 30, 60, 180, 360, 720, 1440, NEVER)

        fun nextInterval(current: Int): Int {
            val index = INTERVAL_CHOICES.indexOf(current)
            return INTERVAL_CHOICES[(index + 1) % INTERVAL_CHOICES.size]
        }
    }
}
