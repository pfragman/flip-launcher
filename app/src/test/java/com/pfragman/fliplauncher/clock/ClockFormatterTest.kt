package com.pfragman.fliplauncher.clock

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class ClockFormatterTest {

    @Test
    fun timePattern_followsExplicitChoiceOverSystem() {
        assertEquals("HH:mm", ClockFormatter.timePattern(TimeFormat.HOURS_24, systemUses24Hours = false))
        assertEquals("h:mm a", ClockFormatter.timePattern(TimeFormat.HOURS_12, systemUses24Hours = true))
    }

    @Test
    fun timePattern_systemUsesDeviceSetting() {
        assertEquals("HH:mm", ClockFormatter.timePattern(TimeFormat.SYSTEM, systemUses24Hours = true))
        assertEquals("h:mm a", ClockFormatter.timePattern(TimeFormat.SYSTEM, systemUses24Hours = false))
    }

    @Test
    fun formatTime_rendersBothStyles() {
        val defaultZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            val threePm = 15 * 3600_000L
            assertEquals("15:00", ClockFormatter.formatTime(threePm, "HH:mm", Locale.US))
            assertEquals("3:00 PM", ClockFormatter.formatTime(threePm, "h:mm a", Locale.US))
        } finally {
            TimeZone.setDefault(defaultZone)
        }
    }

    @Test
    fun nextFamily_cyclesAndIncludesCustomOnlyWithFile() {
        assertEquals("sans-serif-light", ClockTypefaces.nextFamily("sans-serif", hasCustomFile = false))
        assertEquals("sans-serif", ClockTypefaces.nextFamily(ClockTypefaces.PIXEL, hasCustomFile = false))
        assertEquals(ClockTypefaces.CUSTOM, ClockTypefaces.nextFamily(ClockTypefaces.PIXEL, hasCustomFile = true))
        assertEquals("sans-serif", ClockTypefaces.nextFamily(ClockTypefaces.CUSTOM, hasCustomFile = true))
    }
}
