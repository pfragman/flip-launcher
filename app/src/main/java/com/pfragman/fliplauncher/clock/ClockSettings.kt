package com.pfragman.fliplauncher.clock

enum class TimeFormat {
    SYSTEM,
    HOURS_12,
    HOURS_24;

    fun next(): TimeFormat = entries[(ordinal + 1) % entries.size]
}

/** Everything the clock needs to draw itself; persisted field by field in SettingsRepository. */
data class ClockSettings(
    val enabled: Boolean = true,
    /** Text size of the time in sp; the date follows it. */
    val timeSp: Int = DEFAULT_TIME_SP,
    val timeFormat: TimeFormat = TimeFormat.SYSTEM,
    val showDate: Boolean = true,
    /** A built-in family name from [ClockTypefaces], or [ClockTypefaces.CUSTOM] for the picked file. */
    val fontFamily: String = ClockTypefaces.DEFAULT_FAMILY,
    /** Absolute path of a copied font file inside app storage, when one was picked. */
    val customFontPath: String? = null
) {
    /** The date grows with the time, but slower, and stays readable under the smallest clock. */
    val dateSp: Float get() = (DATE_BASE_SP + timeSp * DATE_PER_TIME_SP).coerceAtLeast(MIN_DATE_SP)

    companion object {
        const val MIN_TIME_SP = 24
        const val MAX_TIME_SP = 88
        const val DEFAULT_TIME_SP = 48
        private const val DATE_BASE_SP = 7.2f
        private const val DATE_PER_TIME_SP = 0.2f
        private const val MIN_DATE_SP = 12f

        /** The size stored by versions that only knew three sizes. */
        fun timeSpOfLegacySize(name: String?): Int? = when (name) {
            "SMALL" -> 34
            "MEDIUM" -> 48
            "LARGE" -> 64
            else -> null
        }
    }
}
