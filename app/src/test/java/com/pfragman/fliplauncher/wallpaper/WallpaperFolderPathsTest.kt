package com.pfragman.fliplauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFolderPathsTest {

    @Test
    fun ancestors_walkFromStorageTopToFolder() {
        assertEquals(
            listOf("839C-1916:", "839C-1916:DCIM", "839C-1916:DCIM/Camera"),
            WallpaperFolderPaths.ancestors("839C-1916:", "839C-1916:DCIM/Camera")
        )
    }

    @Test
    fun ancestors_workBelowAGrantedSubfolder() {
        assertEquals(
            listOf("primary:Pictures", "primary:Pictures/Walls"),
            WallpaperFolderPaths.ancestors("primary:Pictures", "primary:Pictures/Walls")
        )
    }

    @Test
    fun ancestors_handleTopUnknownAndForeignIds() {
        assertEquals(listOf("839C-1916:"), WallpaperFolderPaths.ancestors("839C-1916:", null))
        assertEquals(listOf("839C-1916:"), WallpaperFolderPaths.ancestors("839C-1916:", "839C-1916:"))
        assertEquals(listOf("839C-1916:", "other:x"), WallpaperFolderPaths.ancestors("839C-1916:", "other:x"))
    }

    @Test
    fun lastSegment_namesFoldersAndStorageTops() {
        assertEquals("Camera", WallpaperFolderPaths.lastSegment("839C-1916:DCIM/Camera"))
        assertEquals("Pictures", WallpaperFolderPaths.lastSegment("primary:Pictures"))
        assertEquals("839C-1916", WallpaperFolderPaths.lastSegment("839C-1916:"))
    }
}
