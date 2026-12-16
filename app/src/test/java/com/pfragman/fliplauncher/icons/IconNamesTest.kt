package com.pfragman.fliplauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconNamesTest {
    private val all = listOf("zebra", "maps", "google_maps", "camera", "apple", "Banana", "maps")

    @Test
    fun ordered_putsThePacksIconThenNameMatchesThenTheRestAlphabetically() {
        val ordered = IconNames.ordered(all, mapped = "google_maps", appLabel = "Maps", packageName = "com.google.android.apps.maps")
        assertEquals(listOf("google_maps", "maps", "apple", "Banana", "camera", "zebra"), ordered.names)
        assertEquals(2, ordered.suggested)
    }

    @Test
    fun ordered_ignoresGenericPackageWords() {
        val ordered = IconNames.ordered(listOf("android_auto", "google_play", "xyz"), mapped = null, appLabel = "Xyz", packageName = "com.google.android.xyz")
        assertEquals(listOf("xyz", "android_auto", "google_play"), ordered.names)
        assertEquals(1, ordered.suggested)
    }

    @Test
    fun ordered_withoutMatches_isPlainAlphabetical() {
        val ordered = IconNames.ordered(all, mapped = "missing", appLabel = "Q", packageName = "a.b")
        assertEquals(listOf("apple", "Banana", "camera", "google_maps", "maps", "zebra"), ordered.names)
        assertEquals(0, ordered.suggested)
    }

    @Test
    fun letterJump_walksTheKeysLettersAndWraps() {
        val names = listOf("maps", "apple", "avocado", "banana", "cherry", "dog")
        // Key 2 = ABC; position 0 is a suggestion and not part of the A-Z list.
        assertEquals(1, IconNames.nextLetterStart(names, from = 0, letters = "ABC", start = 1))
        assertEquals(3, IconNames.nextLetterStart(names, from = 1, letters = "ABC", start = 1))
        assertEquals(4, IconNames.nextLetterStart(names, from = 3, letters = "ABC", start = 1))
        assertEquals(1, IconNames.nextLetterStart(names, from = 4, letters = "ABC", start = 1))
        assertNull(IconNames.nextLetterStart(names, from = 0, letters = "WXYZ", start = 1))
    }

    @Test
    fun readable_dropsUnderscores() {
        assertEquals("ic google maps", IconNames.readable("ic_google_maps"))
    }
}
