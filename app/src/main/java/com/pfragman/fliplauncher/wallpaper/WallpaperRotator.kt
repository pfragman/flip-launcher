package com.pfragman.fliplauncher.wallpaper

import android.net.Uri
import com.pfragman.fliplauncher.data.SettingsRepository
import kotlin.random.Random

/** Decides which folder picture is shown and remembers it; shared by the home screen and Settings. */
class WallpaperRotator(
    private val settings: SettingsRepository,
    private val random: Random = Random.Default
) {
    /** The stored picture, the next one when a change is due or [forceAdvance] is set, or the first. */
    fun pick(images: List<Uri>, nowMs: Long, forceAdvance: Boolean): Uri? {
        val stored = settings.getWallpaperCurrentUri()?.takeIf { it in images }
            ?: return store(images.firstOrNull(), nowMs)
        val due = forceAdvance || WallpaperRotationPolicy.isDue(
            settings.getWallpaperLastChangeMs(),
            nowMs,
            settings.getWallpaperOptions().intervalMinutes
        )
        return if (due) advance(images, nowMs) else stored
    }

    /** Moves on from the picture on screen, which is the first one when nothing is stored yet. */
    fun advance(images: List<Uri>, nowMs: Long): Uri? {
        val shown = WallpaperRotationPolicy.shownPicture(images, settings.getWallpaperCurrentUri())
        val order = settings.getWallpaperOptions().order
        return store(WallpaperRotationPolicy.following(images, shown, order, random), nowMs)
    }

    private fun store(picture: Uri?, nowMs: Long): Uri? {
        picture?.let { settings.setWallpaperCurrent(it, nowMs) }
        return picture
    }
}
