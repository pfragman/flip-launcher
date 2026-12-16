package com.pfragman.fliplauncher.clock

import com.pfragman.fliplauncher.wallpaper.WallpaperOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSettingsTest {

    @Test
    fun dateSize_followsTheTimeAndStaysReadable() {
        assertEquals(16.8f, ClockSettings(timeSp = 48).dateSp, 0.01f)
        assertTrue(ClockSettings(timeSp = 88).dateSp > ClockSettings(timeSp = 48).dateSp)
        assertEquals(12f, ClockSettings(timeSp = ClockSettings.MIN_TIME_SP).dateSp, 0.01f)
    }

    @Test
    fun legacySizes_keepTheSizeTheyHad() {
        assertEquals(34, ClockSettings.timeSpOfLegacySize("SMALL"))
        assertEquals(48, ClockSettings.timeSpOfLegacySize("MEDIUM"))
        assertEquals(64, ClockSettings.timeSpOfLegacySize("LARGE"))
        assertNull(ClockSettings.timeSpOfLegacySize(null))
    }

    @Test
    fun dim_isAColorOnlyAboveZeroAndKeepsLegacyStrengths() {
        assertNull(WallpaperOptions(dimPercent = 0).dimColor)
        assertEquals(0x7F shl 24, WallpaperOptions(dimPercent = 50).dimColor)
        assertEquals(WallpaperOptions(dimPercent = 80).dimColor, WallpaperOptions(dimPercent = 100).dimColor)
        assertEquals(30, WallpaperOptions.dimPercentOfLegacy("MEDIUM"))
        assertNull(WallpaperOptions.dimPercentOfLegacy(null))
    }
}
