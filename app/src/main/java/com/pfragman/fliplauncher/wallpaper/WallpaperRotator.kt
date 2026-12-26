package com.pfragman.fliplauncher.wallpaper

import android.net.Uri
import com.pfragman.fliplauncher.data.SettingsRepository
import kotlin.random.Random

/** Decides which folder picture is shown and remembers it; shared by the home screen and Settings. */
class WallpaperRotator(
    private val settings: SettingsRepository,
    private val random: Random = Random.Default
) {
    /** The stored picture, the next one when a timed change is due, or the first. */
    fun pick(images: List<Uri>, nowMs: Long): Uri? {
        val stored = settings.getWallpaperCurrentUri()?.takeIf { it in images }
            ?: return store(images.firstOrNull(), nowMs)
        return if (isDue(nowMs)) advance(images, nowMs) else stored
    }

    /** The stored picture while it may stay up; null when there is none yet or a timed change is due. */
    fun currentUnlessDue(nowMs: Long): Uri? = settings.getWallpaperCurrentUri()?.takeUnless { isDue(nowMs) }

    /** Moves on from the picture on screen to the [upcoming] one. */
    fun advance(images: List<Uri>, nowMs: Long): Uri? {
        val next = chooseUpcoming(images)
        settings.setWallpaperUpcomingUri(null)
        return store(next, nowMs)
    }

    /**
     * The picture that comes after the one on screen. It is chosen once and remembered, so a
     * shuffled folder goes to the one that was made ready ahead of time.
     */
    fun upcoming(images: List<Uri>): Uri? {
        val chosen = chooseUpcoming(images)
        if (chosen != settings.getWallpaperUpcomingUri()) {
            settings.setWallpaperUpcomingUri(chosen)
        }
        return chosen
    }

    private fun chooseUpcoming(images: List<Uri>): Uri? {
        val shown = WallpaperRotationPolicy.shownPicture(images, settings.getWallpaperCurrentUri())
        val order = settings.getWallpaperOptions().order
        settings.getWallpaperUpcomingUri()
            ?.takeIf { WallpaperRotationPolicy.canFollow(images, shown, it, order) }
            ?.let { return it }
        return WallpaperRotationPolicy.following(images, shown, order, random)
    }

    private fun isDue(nowMs: Long): Boolean = WallpaperRotationPolicy.isDue(
        settings.getWallpaperLastChangeMs(),
        nowMs,
        settings.getWallpaperOptions().intervalMinutes
    )

    private fun store(picture: Uri?, nowMs: Long): Uri? {
        picture?.let { settings.setWallpaperCurrent(it, nowMs) }
        return picture
    }
}
