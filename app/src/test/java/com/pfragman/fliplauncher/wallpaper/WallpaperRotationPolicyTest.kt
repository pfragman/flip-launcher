package com.pfragman.fliplauncher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WallpaperRotationPolicyTest {

    @Test
    fun isDue_whenNeverChanged_isTrue() {
        assertTrue(WallpaperRotationPolicy.isDue(lastChangeMs = 0L, nowMs = 1_000L, intervalMinutes = 60))
    }

    @Test
    fun isDue_respectsInterval() {
        val hour = 60 * 60_000L
        assertFalse(WallpaperRotationPolicy.isDue(lastChangeMs = hour, nowMs = hour + hour - 1, intervalMinutes = 60))
        assertTrue(WallpaperRotationPolicy.isDue(lastChangeMs = hour, nowMs = hour + hour, intervalMinutes = 60))
    }

    @Test
    fun delayUntilDue_neverBelowOneMinute() {
        val delay = WallpaperRotationPolicy.delayUntilDue(lastChangeMs = 0L, nowMs = 5_000_000L, intervalMinutes = 15)
        assertEquals(WallpaperRotationPolicy.MIN_TICK_MS, delay)
    }

    @Test
    fun delayUntilDue_returnsRemainingTime() {
        val delay = WallpaperRotationPolicy.delayUntilDue(lastChangeMs = 100_000L, nowMs = 160_000L, intervalMinutes = 15)
        assertEquals(15 * 60_000L - 60_000L, delay)
    }

    @Test
    fun nextAfter_wrapsAroundAndHandlesUnknownCurrent() {
        val items = listOf("a", "b", "c")
        assertEquals("b", WallpaperRotationPolicy.nextAfter(items, "a"))
        assertEquals("a", WallpaperRotationPolicy.nextAfter(items, "c"))
        assertEquals("a", WallpaperRotationPolicy.nextAfter(items, "zzz"))
        assertEquals("a", WallpaperRotationPolicy.nextAfter(items, null))
        assertNull(WallpaperRotationPolicy.nextAfter(emptyList<String>(), null))
    }

    @Test
    fun homeOpenInterval_onlyFirstChangeIsDue_andHasNoTimer() {
        val interval = WallpaperOptions.ON_HOME_OPEN
        assertTrue(WallpaperRotationPolicy.isDue(lastChangeMs = 0L, nowMs = 1_000L, intervalMinutes = interval))
        assertFalse(WallpaperRotationPolicy.isDue(lastChangeMs = 1L, nowMs = 100_000_000L, intervalMinutes = interval))
        assertNull(WallpaperRotationPolicy.delayUntilDue(lastChangeMs = 1L, nowMs = 2L, intervalMinutes = interval))
    }

    @Test
    fun randomOther_neverRepeatsCurrent_andReachesEveryOtherPicture() {
        val items = listOf("a", "b", "c", "d")
        val random = Random(42)
        val drawn = (1..200).map { WallpaperRotationPolicy.randomOther(items, "b", random) }.toSet()
        assertEquals(setOf("a", "c", "d"), drawn)
    }

    @Test
    fun randomOther_handlesSmallLists() {
        val random = Random(1)
        assertNull(WallpaperRotationPolicy.randomOther(emptyList<String>(), null, random))
        assertEquals("a", WallpaperRotationPolicy.randomOther(listOf("a"), "a", random))
        assertEquals("b", WallpaperRotationPolicy.randomOther(listOf("a", "b"), "a", random))
    }

    @Test
    fun never_isNotDueByTimeAndHasNoTimer() {
        assertFalse(WallpaperRotationPolicy.isDue(1_000L, Long.MAX_VALUE / 2, WallpaperOptions.NEVER))
        assertNull(WallpaperRotationPolicy.delayUntilDue(1_000L, 2_000L, WallpaperOptions.NEVER))
        assertFalse(WallpaperOptions(intervalMinutes = WallpaperOptions.NEVER).rotatesOnHomeOpen)
    }

    @Test
    fun nextInterval_cyclesThroughChoicesAndRecoversFromUnknownValues() {
        assertEquals(1, WallpaperOptions.nextInterval(WallpaperOptions.ON_HOME_OPEN))
        assertEquals(WallpaperOptions.NEVER, WallpaperOptions.nextInterval(1440))
        assertEquals(WallpaperOptions.ON_HOME_OPEN, WallpaperOptions.nextInterval(WallpaperOptions.NEVER))
        assertEquals(WallpaperOptions.ON_HOME_OPEN, WallpaperOptions.nextInterval(7))
    }

    @Test
    fun shownPicture_fallsBackToFirstWhenNothingValidIsStored() {
        val items = listOf("a", "b", "c")
        assertEquals("b", WallpaperRotationPolicy.shownPicture(items, "b"))
        assertEquals("a", WallpaperRotationPolicy.shownPicture(items, null))
        assertEquals("a", WallpaperRotationPolicy.shownPicture(items, "deleted"))
        assertNull(WallpaperRotationPolicy.shownPicture(emptyList<String>(), "a"))
    }

    @Test
    fun following_afterFreshPick_movesPastTheFirstPicture() {
        // Right after a folder is picked nothing is stored and the first picture is on screen.
        val items = listOf("a", "b", "c")
        val shown = WallpaperRotationPolicy.shownPicture(items, null)
        assertEquals("b", WallpaperRotationPolicy.following(items, shown, WallpaperOrder.IN_ORDER, Random(3)))
        val shuffled = WallpaperRotationPolicy.following(items, shown, WallpaperOrder.SHUFFLE, Random(3))
        assertTrue(shuffled == "b" || shuffled == "c")
    }

    @Test
    fun canFollow_inOrder_onlyAcceptsTheNextPicture() {
        val items = listOf("a", "b", "c")
        assertTrue(WallpaperRotationPolicy.canFollow(items, "a", "b", WallpaperOrder.IN_ORDER))
        assertFalse(WallpaperRotationPolicy.canFollow(items, "a", "c", WallpaperOrder.IN_ORDER))
        assertTrue(WallpaperRotationPolicy.canFollow(items, "c", "a", WallpaperOrder.IN_ORDER))
    }

    @Test
    fun canFollow_shuffle_acceptsAnyOtherPictureStillInTheFolder() {
        val items = listOf("a", "b", "c")
        assertTrue(WallpaperRotationPolicy.canFollow(items, "a", "c", WallpaperOrder.SHUFFLE))
        assertFalse(WallpaperRotationPolicy.canFollow(items, "a", "a", WallpaperOrder.SHUFFLE))
        assertFalse(WallpaperRotationPolicy.canFollow(items, "a", "deleted", WallpaperOrder.SHUFFLE))
    }

    @Test
    fun canFollow_singlePicture_followsItself() {
        assertTrue(WallpaperRotationPolicy.canFollow(listOf("a"), "a", "a", WallpaperOrder.IN_ORDER))
    }
}
