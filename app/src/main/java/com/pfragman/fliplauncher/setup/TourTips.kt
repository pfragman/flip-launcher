package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.keys.KeyMappings
import com.pfragman.fliplauncher.navigation.LauncherPageId

/** The one thing to try on each page while looking around, and what is said once it was tried. */
object TourTips {

    /** Null for pages setup has nothing to say about. */
    @StringRes
    fun tip(page: LauncherPageId, tried: Boolean, picksFavorite: Boolean): Int? = when (page) {
        LauncherPageId.APP_DRAWER -> when {
            picksFavorite -> R.string.tour_pick
            tried -> R.string.tour_apps_done
            else -> R.string.tour_apps
        }
        LauncherPageId.FAVORITES -> if (tried) R.string.tour_favorites_done else R.string.tour_favorites
        LauncherPageId.QUICK_TOGGLES -> if (tried) R.string.tour_quick_done else R.string.tour_quick
        LauncherPageId.SETTINGS -> R.string.tour_settings
        LauncherPageId.SPEED_DIAL, LauncherPageId.MAIN, LauncherPageId.SETUP -> null
    }

    /** True when this press is what [page] asked for. Favorites counts the app added, not a key. */
    fun isTry(page: LauncherPageId, keyCode: Int): Boolean = when (page) {
        LauncherPageId.APP_DRAWER -> keyCode in KeyEvent.KEYCODE_2..KeyEvent.KEYCODE_9
        LauncherPageId.QUICK_TOGGLES -> keyCode == KeyEvent.KEYCODE_4
        else -> false
    }

    /**
     * Setup shows the pages, it does not use them: moving around and what the tips say works, and
     * nothing opens. [isAction] is a modifier key.
     */
    fun allows(page: LauncherPageId, keyCode: Int, isAction: Boolean, picksFavorite: Boolean): Boolean = when {
        picksFavorite -> true
        isAction || keyCode == KeyEvent.KEYCODE_CALL || keyCode == KeyEvent.KEYCODE_CAMERA -> false
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER -> page == LauncherPageId.FAVORITES
        KeyMappings.types(keyCode) -> page != LauncherPageId.QUICK_TOGGLES || isTry(page, keyCode)
        else -> true
    }
}
