package com.pfragman.fliplauncher.ui

import android.graphics.Color
import android.view.View
import android.view.Window

/**
 * Same system bar setup as the phone's stock home: the wallpaper runs behind a see-through
 * status bar, and the bottom soft-key bar is hidden. Immersive, so a stray touch (or a mouse
 * click in the emulator) does not bring the bar back.
 */
@Suppress("DEPRECATION") // systemUiVisibility is the system bar API on the Android 10 target.
object SystemBars {
    private const val HIDE_SOFT_KEY_BAR =
        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE

    private const val FULL_SCREEN = HIDE_SOFT_KEY_BAR or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

    /** For the launcher window: draws edge to edge; content must pad itself by the status bar inset. */
    fun drawBehind(window: Window) {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = FULL_SCREEN
    }

    /** For popups: keeps the soft-key bar hidden while they have focus. */
    fun hideSoftKeyBar(window: Window?) {
        window?.decorView?.systemUiVisibility = HIDE_SOFT_KEY_BAR
    }
}
