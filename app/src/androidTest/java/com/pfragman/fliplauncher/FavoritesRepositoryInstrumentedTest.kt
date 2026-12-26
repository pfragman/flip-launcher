package com.pfragman.fliplauncher

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.FavoritesRepository
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoritesRepositoryInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        val repository = FavoritesRepository(context)
        listOf(A, B, C).forEachIndexed(repository::setSlot)
    }

    @Test
    fun slots_areStillThereForTheNextReader() {
        assertEquals(listOf(A, B, C), FavoritesRepository(context).getSlots())
    }

    @Test
    fun removingAFavorite_keepsTheOthersInTheirSlots() {
        val repository = FavoritesRepository(context)
        repository.setSlot(1, null)
        assertEquals(listOf(A, null, C), repository.getSlots())
    }

    @Test
    fun trimTo_removesWhatNoLongerFits_andCountsIt() {
        val repository = FavoritesRepository(context)
        assertEquals(1, repository.trimTo(2))
        assertEquals(listOf(A, B), repository.getSlots())
    }

    private companion object {
        const val PREFS_NAME = "fliplauncher_prefs"
        const val A = "com.example.a/.Main"
        const val B = "com.example.b/.Main"
        const val C = "com.example.c/.Main"
    }
}
