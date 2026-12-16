package com.pfragman.fliplauncher.clock

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pure formatting rules, kept free of Android so they can be unit tested. */
object ClockFormatter {

    fun timePattern(format: TimeFormat, systemUses24Hours: Boolean): String {
        val use24 = when (format) {
            TimeFormat.SYSTEM -> systemUses24Hours
            TimeFormat.HOURS_12 -> false
            TimeFormat.HOURS_24 -> true
        }
        return if (use24) "HH:mm" else "h:mm a"
    }

    fun formatTime(nowMs: Long, pattern: String, locale: Locale): String {
        return SimpleDateFormat(pattern, locale).format(Date(nowMs))
    }

    fun formatDate(nowMs: Long, pattern: String, locale: Locale): String {
        return SimpleDateFormat(pattern, locale).format(Date(nowMs))
    }
}
