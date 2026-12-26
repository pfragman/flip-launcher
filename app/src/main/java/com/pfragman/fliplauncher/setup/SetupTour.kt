package com.pfragman.fliplauncher.setup

import android.content.Context
import android.view.KeyEvent
import android.widget.TextView
import androidx.core.view.isVisible
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.FavoritesRepository
import com.pfragman.fliplauncher.navigation.LauncherPageId

/** Where the first-start setup is, and the tip above the modifier keys on the real pages it opens. */
class SetupTour(private val context: Context, private val tipView: TextView) {
    private val store = SetupStore(context)

    /** Null once setup is finished. Until then its page stands in for home. */
    var stage: SetupStage? = store.stage()
        private set

    /** True once the user did what the tip on this page says. */
    private var tried = false

    /** True after a key that setup does not let through. */
    private var blocked = false

    fun goTo(next: SetupStage) {
        stage = next
        store.goTo(next)
    }

    fun start() {
        store.start()
        stage = store.stage()
    }

    fun finish() {
        store.finish()
        stage = null
    }

    /** True on a real page while setup only shows it. */
    fun isLookingAt(page: LauncherPageId): Boolean =
        stage == SetupStage.LOOK_AROUND && page != LauncherPageId.SETUP && page != LauncherPageId.MAIN

    /** True when setup keeps this key from [page]; the tip then says so, until a key that works. */
    fun keeps(event: KeyEvent, keyCode: Int, isAction: Boolean, page: LauncherPageId, picksFavorite: Boolean): Boolean {
        if (!isLookingAt(page)) {
            return false
        }
        val allowed = TourTips.allows(page, keyCode, isAction, picksFavorite)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            blocked = !allowed
            tried = tried || allowed && TourTips.isTry(page, keyCode)
            showTip(page, picksFavorite)
        }
        return !allowed
    }

    /** The page tried to open another app, which it may not while setup shows it. */
    fun onAppBlocked(page: LauncherPageId, picksFavorite: Boolean) {
        blocked = true
        showTip(page, picksFavorite)
    }

    fun onPageChanged() {
        tried = false
        blocked = false
    }

    fun showTip(page: LauncherPageId, picksFavorite: Boolean) {
        val tip = if (isLookingAt(page)) {
            val done = if (page == LauncherPageId.FAVORITES) hasFavorite() else tried
            if (blocked) R.string.tour_not_now else TourTips.tip(page, done, picksFavorite)
        } else {
            null
        }
        tipView.isVisible = tip != null
        if (tip != null) tipView.setText(tip)
    }

    private fun hasFavorite(): Boolean = FavoritesRepository(context).getSlots().any { it != null }
}
