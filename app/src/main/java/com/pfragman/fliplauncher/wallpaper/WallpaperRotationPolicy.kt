package com.pfragman.fliplauncher.wallpaper

import kotlin.random.Random

/** Pure rotation rules so they can be unit tested without Android. */
object WallpaperRotationPolicy {
    const val MIN_TICK_MS = 60_000L

    /** A zero interval means "on home open" and a negative one "never", so time alone never makes a change due after the first. */
    fun isDue(lastChangeMs: Long, nowMs: Long, intervalMinutes: Int): Boolean {
        if (lastChangeMs <= 0L) {
            return true
        }
        if (intervalMinutes <= 0) {
            return false
        }
        return nowMs - lastChangeMs >= intervalMs(intervalMinutes)
    }

    /** Milliseconds until the next change, never shorter than one minute; null when there is no timer. */
    fun delayUntilDue(lastChangeMs: Long, nowMs: Long, intervalMinutes: Int): Long? {
        if (intervalMinutes <= 0) {
            return null
        }
        val remaining = lastChangeMs + intervalMs(intervalMinutes) - nowMs
        return remaining.coerceAtLeast(MIN_TICK_MS)
    }

    /** Next entry after [current] in a sorted list, wrapping around; first entry when current is unknown. */
    fun <T> nextAfter(items: List<T>, current: T?): T? {
        if (items.isEmpty()) {
            return null
        }
        val currentIndex = items.indexOf(current)
        if (currentIndex < 0) {
            return items.first()
        }
        return items[(currentIndex + 1) % items.size]
    }

    /** The picture on screen: the stored one while it is still in the folder, otherwise the first. */
    fun <T> shownPicture(items: List<T>, stored: T?): T? {
        return stored?.takeIf { it in items } ?: items.firstOrNull()
    }

    /** The picture that comes after [shown] for the chosen order. */
    fun <T> following(items: List<T>, shown: T?, order: WallpaperOrder, random: Random): T? {
        return when (order) {
            WallpaperOrder.IN_ORDER -> nextAfter(items, shown)
            WallpaperOrder.SHUFFLE -> randomOther(items, shown, random)
        }
    }

    /** Whether [candidate] may come after [shown]: still in the folder, a different picture, and next in line for [order]. */
    fun <T> canFollow(items: List<T>, shown: T?, candidate: T, order: WallpaperOrder): Boolean {
        if (candidate !in items) {
            return false
        }
        if (items.size == 1) {
            return true
        }
        if (candidate == shown) {
            return false
        }
        return order == WallpaperOrder.SHUFFLE || candidate == nextAfter(items, shown)
    }

    /** A random entry that is never [current] unless it is the only one. */
    fun <T> randomOther(items: List<T>, current: T?, random: Random): T? {
        if (items.size <= 1) {
            return items.firstOrNull()
        }
        val currentIndex = items.indexOf(current)
        if (currentIndex < 0) {
            return items[random.nextInt(items.size)]
        }
        // Draw from the other n-1 slots, then step over the current one.
        val drawn = random.nextInt(items.size - 1)
        return items[if (drawn >= currentIndex) drawn + 1 else drawn]
    }

    private fun intervalMs(intervalMinutes: Int): Long {
        return intervalMinutes.coerceAtLeast(1) * 60_000L
    }
}
