package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository

/**
 * Common key handling for the launcher's popups: a remapped center key still selects, the left
 * soft key closes the popup (the bar says so), and the soft-key bar stays hidden underneath.
 * A popup may also put one action of its own on the right soft key.
 */
object LauncherPopup {
    private val leftPressedInPopup = java.util.WeakHashMap<Dialog, Boolean>().let { java.util.Collections.newSetFromMap(it) }

    /** The right soft key's label and what it does. */
    class RightKey(val label: String, val onPress: () -> Unit)

    fun attach(dialog: Dialog, onBack: ((KeyEvent) -> Boolean)? = null, right: RightKey? = null) {
        val map = SettingsRepository(dialog.context).getSoftKeyMap()
        SystemBars.hideSoftKeyBar(dialog.window)
        dialog.setOnKeyListener { _, keyCode, event -> handleKey(dialog, map, keyCode, event, onBack, right) }
        showLabelsWhileOpen(dialog, right?.label)
    }

    private fun handleKey(
        dialog: Dialog,
        map: SoftKeyMap,
        keyCode: Int,
        event: KeyEvent,
        onBack: ((KeyEvent) -> Boolean)?,
        right: RightKey?
    ): Boolean {
        if (SoftKeyCodes.isRemappedCenter(keyCode, map)) {
            dialog.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount))
            return true
        }
        if (SoftKeyCodes.softKeyFor(keyCode, map) == SoftKey.LEFT) {
            // Close on the release of a press that started in this popup; the release of the
            // press that opened it also lands here and must not close it again.
            if (event.action == KeyEvent.ACTION_DOWN) {
                leftPressedInPopup.add(dialog)
            } else if (event.action == KeyEvent.ACTION_UP && leftPressedInPopup.remove(dialog)) {
                dialog.dismiss()
            }
            return true
        }
        if (right != null && SoftKeyCodes.softKeyFor(keyCode, map) == SoftKey.RIGHT) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                right.onPress()
            }
            return true
        }
        return keyCode == KeyEvent.KEYCODE_BACK && onBack?.invoke(event) == true
    }

    private fun showLabelsWhileOpen(dialog: Dialog, rightLabel: String?) {
        val activity = launcherOf(dialog.context) ?: return
        val labels = SoftKeys(left = activity.getString(R.string.soft_key_close), right = rightLabel)
        // Also cleared by the activity when it gets window focus back, i.e. when every popup is gone.
        dialog.setOnShowListener {
            activity.setSoftKeyOverride(dialog, labels)
            dialog.window?.decorView?.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: android.view.View) = Unit
                override fun onViewDetachedFromWindow(v: android.view.View) = activity.setSoftKeyOverride(dialog, null)
            })
        }
    }

    /** A dialog wraps its context in a theme wrapper, so the activity sits one or more levels down. */
    private fun launcherOf(context: Context): MainActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is MainActivity) {
                return current
            }
            current = current.baseContext
        }
        return null
    }
}
