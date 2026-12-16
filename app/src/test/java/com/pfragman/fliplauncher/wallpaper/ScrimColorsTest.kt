package com.pfragman.fliplauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrimColorsTest {

    @Test
    fun missingLayerLeavesTheOther() {
        assertEquals(0x80000000.toInt(), ScrimColors.over(null, 0x80000000.toInt()))
        assertEquals(0xBF000000.toInt(), ScrimColors.over(0xBF000000.toInt(), null))
        assertNull(ScrimColors.over(null, null))
    }

    @Test
    fun pageScrimOverStrongDimMatchesDrawingBoth() {
        // 0.75 over 0.5 lets 0.25 * 0.5 = 12.5% of the picture through, i.e. 87.5% black.
        assertEquals(0xDF000000.toInt(), ScrimColors.over(0xBF000000.toInt(), 0x80000000.toInt()))
    }

    @Test
    fun colorsMixByTheirCoverage() {
        // Opaque red over anything stays opaque red.
        assertEquals(0xFFFF0000.toInt(), ScrimColors.over(0xFFFF0000.toInt(), 0x800000FF.toInt()))
    }
}
