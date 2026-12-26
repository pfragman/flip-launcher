package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams

/** The popups that are open, in the order they came up, and what each puts on the modifier key bar. */
class OpenPopups(private val pages: View, private val dim: View, private val bar: View) {
    private val labels = linkedMapOf<Dialog, ModifierKeys>()

    /** The labels of the popup on top; null without one. */
    fun modifierKeys(): ModifierKeys? = labels.values.lastOrNull()

    fun set(popup: Dialog, keys: ModifierKeys?) {
        if (keys == null) labels.remove(popup) else labels[popup] = keys
    }

    fun forgetClosed() {
        labels.keys.removeAll { !it.isShowing }
    }

    fun dismissAll() = labels.keys.toList().forEach { it.dismiss() }

    /** Darkens the page down to the modifier key bar, and any popup that has another one on top of it. */
    fun dimBehind() {
        val popups = labels.keys.toList()
        popups.forEachIndexed { index, popup -> LauncherPopup.setCovered(popup, index < popups.lastIndex) }
        dim.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = if (bar.isVisible) pages.height - bar.top else 0
        }
        dim.isVisible = popups.isNotEmpty()
    }
}
