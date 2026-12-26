package com.pfragman.fliplauncher.setup

import android.view.KeyEvent
import androidx.annotation.StringRes
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.navigation.LauncherPageId
import com.pfragman.fliplauncher.ui.ModifierKey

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
        LauncherPageId.SETTINGS -> if (tried) R.string.tour_settings_done else R.string.tour_settings
        LauncherPageId.SPEED_DIAL, LauncherPageId.MAIN, LauncherPageId.SETUP -> null
    }

    /** True when this press is what [page] asked for. Favorites counts the app added, not a key. */
    fun isTry(page: LauncherPageId, keyCode: Int, modifierKey: ModifierKey?): Boolean = when (page) {
        LauncherPageId.APP_DRAWER -> keyCode in KeyEvent.KEYCODE_2..KeyEvent.KEYCODE_9
        LauncherPageId.QUICK_TOGGLES -> keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_6
        LauncherPageId.SETTINGS -> modifierKey == ModifierKey.RIGHT
        else -> false
    }
}
