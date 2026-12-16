package com.pfragman.fliplauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperCoverSizeTest {

    @Test
    fun largeLandscapePhotoShrinksUntilItsHeightFitsTheScreen() {
        assertEquals(1139 to 854, WallpaperLoader.coverSize(2000, 1500, 480, 854))
    }

    @Test
    fun tallPictureShrinksUntilItsWidthFitsTheScreen() {
        assertEquals(480 to 1040, WallpaperLoader.coverSize(540, 1170, 480, 854))
    }

    @Test
    fun pictureAlreadyNoBiggerThanTheScreenIsLeftAlone() {
        assertNull(WallpaperLoader.coverSize(480, 854, 480, 854))
        assertNull(WallpaperLoader.coverSize(400, 600, 480, 854))
    }

    @Test
    fun badSizesAreLeftAlone() {
        assertNull(WallpaperLoader.coverSize(0, 100, 480, 854))
        assertNull(WallpaperLoader.coverSize(100, 100, 0, 854))
    }
}
