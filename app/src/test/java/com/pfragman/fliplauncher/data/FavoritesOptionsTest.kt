package com.pfragman.fliplauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FavoritesOptionsTest {

    @Test
    fun defaultsMatchTheStockMenu() {
        val options = FavoritesOptions()
        assertEquals(12, options.capacity)
        assertFalse(options.showNames)
        assertFalse(options.showKeys)
    }

    @Test
    fun sizeCyclesUpTo4By6() {
        assertEquals(4, FavoritesOptions(columns = 3).withNextColumns().columns)
        assertEquals(2, FavoritesOptions(columns = 4).withNextColumns().columns)
        assertEquals(6, FavoritesOptions(rows = 5).withNextRows().rows)
        assertEquals(2, FavoritesOptions(rows = 6).withNextRows().rows)
    }
}
