package com.pfragman.fliplauncher.clock

enum class ClockSize(val timeSp: Float, val dateSp: Float) {
    SMALL(34f, 12f),
    MEDIUM(48f, 13f),
    LARGE(64f, 15f);

    fun next(): ClockSize = entries[(ordinal + 1) % entries.size]
}

enum class TimeFormat {
    SYSTEM,
    HOURS_12,
    HOURS_24;

    fun next(): TimeFormat = entries[(ordinal + 1) % entries.size]
}

/** Everything the clock needs to draw itself; persisted field by field in SettingsRepository. */
data class ClockSettings(
    val enabled: Boolean = true,
    val size: ClockSize = ClockSize.MEDIUM,
    val timeFormat: TimeFormat = TimeFormat.SYSTEM,
    val showDate: Boolean = true,
    /** A built-in family name from [ClockTypefaces], or [ClockTypefaces.CUSTOM] for the picked file. */
    val fontFamily: String = ClockTypefaces.DEFAULT_FAMILY,
    /** Absolute path of a copied font file inside app storage, when one was picked. */
    val customFontPath: String? = null
)
