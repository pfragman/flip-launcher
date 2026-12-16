package com.pfragman.fliplauncher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pfragman.fliplauncher.data.FavoritesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoritesRepositoryInstrumentedTest {

    private lateinit var repository: FavoritesRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        repository = FavoritesRepository(context)
    }

    @Test
    fun toggleFavorite_addsThenRemovesPackage() {
        val packageName = "com.example.app"

        val added = repository.toggleFavorite(packageName)
        assertTrue(added)
        assertTrue(repository.isFavorite(packageName))

        val removed = repository.toggleFavorite(packageName)
        assertFalse(removed)
        assertFalse(repository.isFavorite(packageName))
    }

    @Test
    fun getFavoritePackages_returnsPersistedValues() {
        repository.toggleFavorite("com.example.a")
        repository.toggleFavorite("com.example.b")

        val favorites = repository.getFavoritePackages()
        assertTrue(favorites.contains("com.example.a"))
        assertTrue(favorites.contains("com.example.b"))
    }

    @Test
    fun removingAFavorite_keepsTheOthersInTheirSlots() {
        repository.toggleFavorite("com.example.a")
        repository.toggleFavorite("com.example.b")
        repository.toggleFavorite("com.example.c")

        repository.toggleFavorite("com.example.b")
        assertEquals(listOf("com.example.a", null, "com.example.c"), repository.getSlots())

        repository.toggleFavorite("com.example.d")
        assertEquals(listOf("com.example.a", "com.example.d", "com.example.c"), repository.getSlots())
    }

    @Test
    fun isFull_followsTheGridCapacity() {
        repository.toggleFavorite("com.example.a", capacity = 2)
        repository.toggleFavorite("com.example.b", capacity = 2)
        assertTrue(repository.isFull(capacity = 2))
        assertFalse(repository.toggleFavorite("com.example.c", capacity = 2))
        assertFalse(repository.isFull(capacity = 12))
    }

    companion object {
        private const val PREFS_NAME = "fliplauncher_prefs"
    }
}
