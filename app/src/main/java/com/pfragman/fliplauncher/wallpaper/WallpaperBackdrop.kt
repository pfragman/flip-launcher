package com.pfragman.fliplauncher.wallpaper

/** What sits behind the launcher's pages. */
enum class WallpaperBackdrop {
    /** The launcher's own plain background. */
    PLAIN,

    /** An opaque picture drawn by the launcher fills the screen. */
    COVERED,

    /** The window is see-through and the phone draws its wallpaper behind it. */
    SYSTEM_WALLPAPER
}
