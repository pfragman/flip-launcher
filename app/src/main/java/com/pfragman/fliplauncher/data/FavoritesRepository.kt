package com.pfragman.fliplauncher.data

import android.content.Context

/** Favorites by slot: slot N always opens the same app until the user changes that slot. */
class FavoritesRepository(context: Context) {
    private val sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * App per slot as a "package/class" key ([LaunchableApp.componentKey]; older versions stored the
     * package only), null for an empty slot; trailing empty slots are left out.
     */
    fun getSlots(): List<String?> = readSlots() ?: migrateOrderedList()

    fun setSlot(index: Int, componentKey: String?) {
        persist(FavoriteSlots.assign(getSlots(), index, componentKey))
    }

    fun swap(first: Int, second: Int) {
        persist(FavoriteSlots.swap(getSlots(), first, second))
    }

    /** Removes favorites that sit past [capacity]; returns how many were removed. */
    fun trimTo(capacity: Int): Int {
        val slots = getSlots()
        val removed = slots.drop(capacity).count { it != null }
        if (removed > 0) {
            persist(FavoriteSlots.trimTo(slots, capacity))
        }
        return removed
    }

    private fun readSlots(): List<String?>? {
        val stored = sharedPreferences.getString(KEY_SLOTS, null) ?: return null
        if (stored.isEmpty()) {
            return emptyList()
        }
        return stored.split(SEPARATOR).map { it.ifBlank { null } }
    }

    /** Older versions kept a gap-free ordered list (and before that a set); keep their order. */
    private fun migrateOrderedList(): List<String?> {
        val ordered = sharedPreferences.getString(KEY_FAVORITES_ORDERED, null)
            ?.split(SEPARATOR)?.filter { it.isNotBlank() }
            ?: sharedPreferences.getStringSet(KEY_LEGACY_FAVORITE_SET, null)?.sorted()
            ?: emptyList()
        persist(ordered)
        return ordered
    }

    private fun persist(slots: List<String?>) {
        sharedPreferences.edit()
            .putString(KEY_SLOTS, slots.dropLastWhile { it == null }.joinToString(SEPARATOR) { it.orEmpty() })
            .remove(KEY_FAVORITES_ORDERED)
            .remove(KEY_LEGACY_FAVORITE_SET)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "fliplauncher_prefs"
        private const val KEY_LEGACY_FAVORITE_SET = "favorite_packages"
        private const val KEY_FAVORITES_ORDERED = "favorite_packages_ordered"
        private const val KEY_SLOTS = "favorite_slots"
        private const val SEPARATOR = "\n"
    }
}
