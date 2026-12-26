package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import com.pfragman.fliplauncher.MainActivity
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.data.SettingsRepository

/**
 * Common key handling for the launcher's popups: a remapped center key still selects, the left
 * modifier key closes the popup (the bar says so), and the system's own bar stays hidden underneath.
 * The launcher darkens what is behind the popup, because the system would darken our bar as well.
 * A popup may also put one action of its own on the right modifier key.
 */
object LauncherPopup {
    private val leftPressedInPopup = java.util.WeakHashMap<Dialog, Boolean>().let { java.util.Collections.newSetFromMap(it) }

    /** The right modifier key's label and what it does. */
    class RightKey(val label: String, val onPress: () -> Unit)

    fun attach(dialog: Dialog, onBack: ((KeyEvent) -> Boolean)? = null, right: RightKey? = null) {
        val map = SettingsRepository(dialog.context).getModifierKeyMap()
        SystemBars.hidePhoneKeyBar(dialog.window)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.setOnKeyListener { _, keyCode, event -> handleKey(dialog, map, keyCode, event, onBack, right) }
        showLabelsWhileOpen(dialog, right?.label)
    }

    private fun handleKey(
        dialog: Dialog,
        map: ModifierKeyMap,
        keyCode: Int,
        event: KeyEvent,
        onBack: ((KeyEvent) -> Boolean)?,
        right: RightKey?
    ): Boolean {
        if (ModifierKeyCodes.isRemappedCenter(keyCode, map)) {
            dialog.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount))
            return true
        }
        if (ModifierKeyCodes.modifierKeyFor(keyCode, map) == ModifierKey.LEFT) {
            // Close on the release of a press that started in this popup; the release of the
            // press that opened it also lands here and must not close it again.
            if (event.action == KeyEvent.ACTION_DOWN) {
                leftPressedInPopup.add(dialog)
            } else if (event.action == KeyEvent.ACTION_UP && leftPressedInPopup.remove(dialog)) {
                dialog.dismiss()
            }
            return true
        }
        if (right != null && ModifierKeyCodes.modifierKeyFor(keyCode, map) == ModifierKey.RIGHT) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                right.onPress()
            }
            return true
        }
        return keyCode == KeyEvent.KEYCODE_BACK && onBack?.invoke(event) == true
    }

    private fun showLabelsWhileOpen(dialog: Dialog, rightLabel: String?) {
        val activity = launcherOf(dialog.context) ?: return
        val labels = ModifierKeys(left = activity.getString(R.string.modifier_key_close), right = rightLabel)
        // Also cleared by the activity when it gets window focus back, i.e. when every popup is gone.
        dialog.window?.decorView?.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = activity.setModifierKeyOverride(dialog, labels)
            override fun onViewDetachedFromWindow(v: View) = activity.setModifierKeyOverride(dialog, null)
        })
    }

    /** Darkens a popup while another one is open on top of it, as much as the page behind them. */
    fun setCovered(dialog: Dialog, covered: Boolean) {
        val decor = dialog.window?.decorView ?: return
        if (covered) {
            decor.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = LightingColorFilter(COVERED_TINT, 0) })
        } else {
            decor.setLayerType(View.LAYER_TYPE_NONE, null)
        }
    }

    /** What the 60% black of popup_dim leaves of each color. */
    private const val COVERED_TINT = 0x666666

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
