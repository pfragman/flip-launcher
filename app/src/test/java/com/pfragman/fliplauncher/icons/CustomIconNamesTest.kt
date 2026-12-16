package com.pfragman.fliplauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomIconNamesTest {

    @Test
    fun iconName_dropsFoldersAndThePictureExtension() {
        assertEquals("com.whatsapp", CustomIconNames.iconName("com.whatsapp.png"))
        assertEquals("com.whatsapp", CustomIconNames.iconName("icons/hdpi/com.whatsapp.WEBP"))
        assertEquals("my_camera", CustomIconNames.iconName("pack\\my_camera.jpg"))
    }

    @Test
    fun iconName_refusesOtherFilesAndUnsafeNames() {
        assertNull(CustomIconNames.iconName("readme.txt"))
        assertNull(CustomIconNames.iconName("appfilter.xml"))
        assertNull(CustomIconNames.iconName(".png"))
        assertNull(CustomIconNames.iconName("..png"))
        assertNull(CustomIconNames.iconName("two words.png"))
        assertNull(CustomIconNames.iconName("noextension"))
    }

    @Test
    fun isFilter_findsAppfilterInAnyFolder() {
        assertTrue(CustomIconNames.isFilter("xml/AppFilter.xml"))
        assertTrue(CustomIconNames.isFilter("appfilter.xml"))
        assertFalse(CustomIconNames.isFilter("drawable.xml"))
    }
}
