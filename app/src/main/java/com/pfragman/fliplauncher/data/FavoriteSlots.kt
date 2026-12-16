package com.pfragman.fliplauncher.data

/** Pure slot rules: a favorite keeps its slot, and so its key, when others are added or removed. */
object FavoriteSlots {

    /**
     * The app a stored slot entry stands for: an exact "package/class" entry, or, for entries saved by
     * older versions (package only), that package's first entry.
     */
    fun resolve(entry: String, apps: List<LaunchableApp>): LaunchableApp? {
        if ('/' in entry) {
            return apps.firstOrNull { it.componentKey == entry }
        }
        return apps.firstOrNull { it.packageName == entry }
    }

    fun firstFree(slots: List<String?>, capacity: Int): Int? {
        return (0 until capacity).firstOrNull { slots.getOrNull(it) == null }
    }

    /** Puts [packageName] into [index], moving it out of any other slot; null clears the slot. */
    fun assign(slots: List<String?>, index: Int, packageName: String?): List<String?> {
        val updated = slots.map { if (packageName != null && it == packageName) null else it }.toMutableList()
        while (updated.size <= index) {
            updated.add(null)
        }
        updated[index] = packageName
        return updated.dropLastWhile { it == null }
    }

    fun swap(slots: List<String?>, first: Int, second: Int): List<String?> {
        val updated = slots.toMutableList()
        while (updated.size <= maxOf(first, second)) {
            updated.add(null)
        }
        updated[first] = slots.getOrNull(second).also { updated[second] = slots.getOrNull(first) }
        return updated.dropLastWhile { it == null }
    }

    /** Slots from [capacity] on no longer exist; their apps stop being favorites. */
    fun trimTo(slots: List<String?>, capacity: Int): List<String?> {
        return slots.take(capacity).dropLastWhile { it == null }
    }
}
