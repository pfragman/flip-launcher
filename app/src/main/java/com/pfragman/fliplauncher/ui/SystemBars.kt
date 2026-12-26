package com.pfragman.fliplauncher.ui

import android.graphics.Color
import android.view.View
import android.view.Window

/**
 * Same system bar setup as the phone's stock home: the wallpaper runs behind a see-through
 * status bar, and the phone's own key bar at the bottom is hidden. Sticky immersive, so the system never drops
 * the hidden state for good: with plain immersive the system's bar now and then came back under
 * our own modifier key bar and stayed until the window next regained focus.
 */
@Suppress("DEPRECATION") // systemUiVisibility is the system bar API on the Android 10 target.
object SystemBars {
    private const val HIDE_PHONE_KEY_BAR =
        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

    private const val FULL_SCREEN = HIDE_PHONE_KEY_BAR or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

    /** For the launcher window: draws edge to edge; content must pad itself by the status bar inset. */
    fun drawBehind(window: Window) {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        keep(window, FULL_SCREEN)
    }

    /** For popups: keeps the phone's own key bar hidden while they have focus. */
    fun hidePhoneKeyBar(window: Window?) {
        window?.let { keep(it, HIDE_PHONE_KEY_BAR) }
    }

    /** Applies the flags, and applies them again whenever the system reports the bar as shown. */
    private fun keep(window: Window, flags: Int) {
        val decor = window.decorView
        decor.setOnSystemUiVisibilityChangeListener { visibility ->
            if (visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0) {
                decor.systemUiVisibility = flags
            }
        }
        decor.systemUiVisibility = flags
    }
}
