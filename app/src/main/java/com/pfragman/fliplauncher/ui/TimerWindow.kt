package com.pfragman.fliplauncher.ui

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import com.pfragman.fliplauncher.R
import com.pfragman.fliplauncher.timer.LauncherTimer
import com.pfragman.fliplauncher.timer.TimerState
import com.pfragman.fliplauncher.timer.TimerState.Phase

/** The timer under the controls while there is one: what is left, Pause or Resume, and Cancel. */
class TimerWindow(private val card: View, private val onChanged: (TimerState?) -> Unit, private val onGone: () -> Unit) {
    private val context = card.context
    private val lengthView: TextView = card.findViewById(R.id.timer_card_length)
    private val leftView: TextView = card.findViewById(R.id.timer_card_left)
    private val pauseButton: TextView = card.findViewById(R.id.timer_card_pause)
    private val cancelButton: TextView = card.findViewById(R.id.timer_card_cancel)
    private val handler = Handler(Looper.getMainLooper())
    private val listener: () -> Unit = ::render

    init {
        onCenter(pauseButton) {
            if (LauncherTimer.state(context)?.phase == Phase.PAUSED) LauncherTimer.resume(context) else LauncherTimer.pause(context)
        }
        onCenter(cancelButton) { LauncherTimer.cancel(context) }
    }

    fun start() {
        LauncherTimer.addListener(listener)
        render()
    }

    fun stop() {
        LauncherTimer.removeListener(listener)
        handler.removeCallbacksAndMessages(null)
    }

    private fun render() {
        handler.removeCallbacksAndMessages(null)
        val state = LauncherTimer.state(context)
        if (state == null) {
            val hadFocus = card.hasFocus()
            card.visibility = View.GONE
            if (hadFocus) onGone()
        } else {
            show(state)
        }
        onChanged(state)
    }

    private fun show(state: TimerState) {
        val ringing = state.phase == Phase.RINGING
        lengthView.text = if (state.phase == Phase.PAUSED) {
            context.getString(R.string.timer_paused)
        } else {
            context.getString(R.string.timer_minutes, state.minutes)
        }
        pauseButton.setText(if (state.phase == Phase.PAUSED) R.string.timer_resume else R.string.timer_pause)
        cancelButton.setText(if (ringing) R.string.timer_stop else R.string.timer_cancel)
        card.visibility = View.VISIBLE
        if (ringing && pauseButton.isFocused) cancelButton.requestFocus()
        pauseButton.visibility = if (ringing) View.GONE else View.VISIBLE
        tick(state)
    }

    private fun tick(state: TimerState) {
        if (state.phase == Phase.RINGING) {
            leftView.setText(R.string.timer_over)
            return
        }
        val left = state.leftMs(LauncherTimer.now())
        leftView.text = TimerState.label(left)
        if (state.phase == Phase.RUNNING) {
            // Just after the shown second changes, so the numbers never skip one.
            handler.postDelayed({ tick(state) }, (left - 1).mod(1000L) + 10)
        }
    }

    /** Acts on key down, like the page's other buttons. */
    private fun onCenter(button: View, action: () -> Unit) {
        button.setOnClickListener { action() }
        button.setOnKeyListener { _, keyCode, event ->
            val isCenter = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
            if (isCenter && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                action()
            }
            isCenter
        }
    }
}
