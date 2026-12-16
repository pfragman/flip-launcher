package com.pfragman.fliplauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteSlotsTest {

    @Test
    fun firstFree_skipsTakenSlotsWithinCapacity() {
        assertEquals(1, FavoriteSlots.firstFree(listOf("a", null, "c"), capacity = 12))
        assertEquals(3, FavoriteSlots.firstFree(listOf("a", "b", "c"), capacity = 12))
        assertNull(FavoriteSlots.firstFree(listOf("a", "b"), capacity = 2))
    }

    @Test
    fun assign_keepsOtherSlotsInPlace() {
        // Removing slot 1 must not shift "c" from slot 2, so its key stays the same.
        assertEquals(listOf("a", null, "c"), FavoriteSlots.assign(listOf("a", "b", "c"), 1, null))
    }

    @Test
    fun assign_movesAnAppThatIsAlreadyAFavorite() {
        assertEquals(listOf(null, null, null, "a"), FavoriteSlots.assign(listOf("a"), 3, "a"))
    }

    @Test
    fun assign_dropsTrailingEmptySlots() {
        assertEquals(listOf("a"), FavoriteSlots.assign(listOf("a", null, "c"), 2, null))
    }

    @Test
    fun swap_exchangesTwoCells_includingAnEmptyOne() {
        assertEquals(listOf("b", "a"), FavoriteSlots.swap(listOf("a", "b"), 0, 1))
        assertEquals(listOf(null, null, "a"), FavoriteSlots.swap(listOf("a"), 0, 2))
    }

    @Test
    fun trimTo_dropsCellsPastTheCapacity() {
        assertEquals(listOf("a"), FavoriteSlots.trimTo(listOf("a", null, null, "d"), 3))
    }

    private val alarm = LaunchableApp("Alarm", "com.android.deskclock", "com.android.deskclock.Alarm")
    private val timer = LaunchableApp("Timer", "com.android.deskclock", "com.android.deskclock.Timer")
    private val stopwatch = LaunchableApp("Stopwatch", "com.android.deskclock", "com.android.deskclock.Stopwatch")

    @Test
    fun resolve_picksTheExactEntryWhenAPackageHasSeveral() {
        val apps = listOf(alarm, stopwatch, timer)
        assertEquals(timer, FavoriteSlots.resolve(timer.componentKey, apps))
        assertEquals(alarm, FavoriteSlots.resolve(alarm.componentKey, apps))
    }

    @Test
    fun resolve_readsPackageOnlyEntriesFromOlderVersions() {
        assertEquals(alarm, FavoriteSlots.resolve("com.android.deskclock", listOf(alarm, stopwatch, timer)))
    }

    @Test
    fun resolve_returnsNullForAnUninstalledApp() {
        assertNull(FavoriteSlots.resolve("com.example.gone/com.example.gone.Main", listOf(alarm)))
        assertNull(FavoriteSlots.resolve("com.example.gone", listOf(alarm)))
    }
}
