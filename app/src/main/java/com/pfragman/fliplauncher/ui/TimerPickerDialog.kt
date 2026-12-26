package com.pfragman.fliplauncher.ui

import android.app.Dialog
import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import com.pfragman.fliplauncher.R

/**
 * Picks a countdown in minutes with the D-pad or number keys (see [TimerMinutes]). Center or the
 * right modifier key starts it, Back or the left modifier key closes without starting.
 */
class TimerPickerDialog(
    private val context: Context,
    initialMinutes: Int,
    private val onClosed: () -> Unit,
    private val onStart: (Int) -> Unit
) {
    private val minutes = TimerMinutes(initialMinutes)
    private lateinit var dialog: Dialog
    private lateinit var valueView: TextView
    private lateinit var hourBar: ProgressBar

    fun show() {
        dialog = Dialog(context, R.style.Theme_Fliplauncher_Window)
        dialog.setContentView(R.layout.dialog_timer)
        val start = LauncherPopup.RightKey(context.getString(R.string.modifier_key_start), ::start)
        LauncherPopup.attach(dialog, right = start)
        dialog.setOnDismissListener { onClosed() }
        dialog.findViewById<TextView>(R.id.window_title).setText(R.string.quick_tile_timer)
        hourBar = dialog.findViewById(R.id.timer_hour)
        valueView = dialog.findViewById(R.id.timer_value)
        valueView.setOnKeyListener(::handleKey)
        render()
        dialog.show()
        val width = (context.resources.displayMetrics.widthPixels * WIDTH_FRACTION).toInt()
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        valueView.requestFocus()
    }

    /** Acts on key down only; the release of the center press that opened the picker lands here too. */
    private fun handleKey(view: View, keyCode: Int, event: KeyEvent): Boolean {
        if (!isPickerKey(keyCode)) {
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            applyKey(keyCode, event.repeatCount)
        }
        return true
    }

    private fun applyKey(keyCode: Int, repeatCount: Int) {
        val digit = digitOf(keyCode)
        val before = minutes.value
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> minutes.step(1)
            KeyEvent.KEYCODE_DPAD_DOWN -> minutes.step(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> minutes.nextFive()
            KeyEvent.KEYCODE_DPAD_LEFT -> minutes.previousFive()
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> if (repeatCount == 0) start()
            else -> if (digit != null && repeatCount == 0) minutes.type(digit)
        }
        if (before < TimerMinutes.LONG && minutes.value >= TimerMinutes.LONG) {
            ShortMessage.show(context, R.string.timer_long)
        }
        render()
    }

    private fun digitOf(keyCode: Int): Int? = when (keyCode) {
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> keyCode - KeyEvent.KEYCODE_0
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> keyCode - KeyEvent.KEYCODE_NUMPAD_0
        else -> null
    }

    private fun isPickerKey(keyCode: Int): Boolean = digitOf(keyCode) != null ||
        keyCode in DPAD_KEYS ||
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER

    private fun start() {
        if (!minutes.canStart) {
            return
        }
        dialog.dismiss()
        onStart(minutes.value)
    }

    private fun render() {
        valueView.text = context.getString(R.string.timer_minutes, minutes.value)
        hourBar.progress = minutes.value
    }

    private companion object {
        const val WIDTH_FRACTION = 0.92f
        val DPAD_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT
        )
    }
}
